package org.andextech.login.access.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.andextech.login.access.model.AccessStatus;
import org.andextech.login.access.model.AuthApplication;
import org.andextech.login.access.model.AuthModule;
import org.andextech.login.access.model.AuthPermission;
import org.andextech.login.access.model.AuthRole;
import org.andextech.login.access.model.AuthRolePermission;
import org.andextech.login.access.model.AuthTenant;
import org.andextech.login.access.model.AuthUserPermissionOverride;
import org.andextech.login.access.model.AuthUserTenantAccess;
import org.andextech.login.access.model.AuthUserTenantRole;
import org.andextech.login.access.repository.ApplicationRepository;
import org.andextech.login.access.repository.ModuleRepository;
import org.andextech.login.access.repository.PermissionRepository;
import org.andextech.login.access.repository.RolePermissionRepository;
import org.andextech.login.access.repository.RoleRepository;
import org.andextech.login.access.repository.TenantRepository;
import org.andextech.login.access.repository.UserPermissionOverrideRepository;
import org.andextech.login.access.repository.UserTenantAccessRepository;
import org.andextech.login.access.repository.UserTenantRoleRepository;
import org.andextech.login.auth.dto.ApplicationCatalogResponse;
import org.andextech.login.auth.dto.BootstrapAdminRequest;
import org.andextech.login.auth.dto.CreateRoleRequest;
import org.andextech.login.auth.dto.CreateTenantRequest;
import org.andextech.login.auth.dto.CreateUserAccessRequest;
import org.andextech.login.auth.dto.GrantTenantAccessRequest;
import org.andextech.login.auth.dto.ResetTempPasswordRequest;
import org.andextech.login.auth.dto.TenantResponse;
import org.andextech.login.auth.dto.UpdatePermissionOverridesRequest;
import org.andextech.login.auth.dto.UpdateRoleRequest;
import org.andextech.login.auth.dto.UpdateUserRolesRequest;
import org.andextech.login.auth.dto.UpdateUserStatusRequest;
import org.andextech.login.auth.dto.UserTenantSummaryResponse;
import org.andextech.login.security.AuthContext;
import org.andextech.login.shared.audit.SecurityAuditService;
import org.andextech.login.shared.exception.BusinessException;
import org.andextech.login.token.service.RefreshTokenService;
import org.andextech.login.user.model.AuthUser;
import org.andextech.login.user.model.UserStatus;
import org.andextech.login.user.repository.UserRepository;
import org.andextech.login.user.service.PasswordHasher;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@ApplicationScoped
public class AccessManagementService {

    private static final String PLATFORM_ADMIN_ROLE = "ADMIN_PLATAFORMA";

    @Inject
    ApplicationRepository applicationRepository;

    @Inject
    TenantRepository tenantRepository;

    @Inject
    ModuleRepository moduleRepository;

    @Inject
    PermissionRepository permissionRepository;

    @Inject
    RoleRepository roleRepository;

    @Inject
    RolePermissionRepository rolePermissionRepository;

    @Inject
    UserRepository userRepository;

    @Inject
    UserTenantAccessRepository userTenantAccessRepository;

    @Inject
    UserTenantRoleRepository userTenantRoleRepository;

    @Inject
    UserPermissionOverrideRepository userPermissionOverrideRepository;

    @Inject
    PermissionResolverService permissionResolverService;

    @Inject
    PasswordHasher passwordHasher;

    @Inject
    RefreshTokenService refreshTokenService;

    @Inject
    SecurityAuditService auditService;

    @Inject
    AuthContext authContext;

    @Inject
    EntityManager entityManager;

    @ConfigProperty(name = "login.bootstrap.secret")
    Optional<String> bootstrapSecret;

    @Transactional
    public UserTenantSummaryResponse bootstrapPlatformAdmin(BootstrapAdminRequest request, String providedSecret) {
        if (bootstrapSecret.isPresent() && !bootstrapSecret.get().isBlank() && !bootstrapSecret.get().equals(providedSecret)) {
            throw BusinessException.forbidden("INVALID_BOOTSTRAP_SECRET", "Secreto de bootstrap invalido");
        }
        if (userRepository.count() > 0) {
            throw BusinessException.conflict("BOOTSTRAP_ALREADY_COMPLETED", "El sistema ya cuenta con usuarios registrados");
        }

        AuthApplication app = findActiveApplication(request.appCode());
        AuthRole adminRole = roleRepository.findAvailableRoleByCode(app.getId(), null, PLATFORM_ADMIN_ROLE)
                .orElseThrow(() -> BusinessException.notFound("ROLE_NOT_FOUND", "Rol " + PLATFORM_ADMIN_ROLE + " no existe para la aplicacion"));

        AuthUser user = createUserEntity(
                request.email(),
                request.username(),
                request.fullName(),
                null,
                null,
                request.phone(),
                request.password(),
                false
        );
        userRepository.persistAndFlush(user);

        AuthUserTenantAccess access = new AuthUserTenantAccess();
        access.setUser(user);
        access.setApplication(app);
        access.setTenant(null);
        access.setDefaultAccess(true);
        access.setStatus(AccessStatus.ACTIVE);
        userTenantAccessRepository.persistAndFlush(access);

        userTenantRoleRepository.persist(new AuthUserTenantRole(access, adminRole));
        entityManager.flush();

        auditService.record("BOOTSTRAP_ADMIN", user.getId(), app.getCode(), null, user.getEmail(), null, "Initial platform administrator created");
        return buildUserSummary(access);
    }

    @Transactional
    public TenantResponse createTenant(CreateTenantRequest request) {
        requirePlatformAdmin();
        AuthApplication app = findActiveApplication(request.appCode());

        String normalizedCode = request.code().trim().toUpperCase(Locale.ROOT);
        if (tenantRepository.findByAppIdAndCode(app.getId(), normalizedCode).isPresent()) {
            throw BusinessException.conflict("TENANT_ALREADY_EXISTS", "Ya existe un negocio con codigo " + normalizedCode);
        }

        AuthTenant tenant = new AuthTenant();
        tenant.setApplication(app);
        tenant.setCode(normalizedCode);
        tenant.setName(request.name().trim());
        tenant.setBusinessType(request.businessType().trim().toUpperCase(Locale.ROOT));
        tenant.setExternalBusinessId(trimToNull(request.externalBusinessId()));
        tenant.setActive(true);
        tenantRepository.persistAndFlush(tenant);

        auditService.record(
                "TENANT_CREATED",
                authContext.getUserId(),
                app.getCode(),
                tenant.getId(),
                tenant.getCode(),
                null,
                "Tenant created: " + tenant.getName()
        );

        return toTenantResponse(tenant);
    }

    public List<TenantResponse> listTenants(String appCode) {
        AuthApplication app = findActiveApplication(appCode);
        if (isPlatformAdmin()) {
            return tenantRepository.listByApplicationId(app.getId()).stream()
                    .map(this::toTenantResponse)
                    .toList();
        }
        Long tenantId = authContext.getTenantInternalId();
        if (tenantId == null) {
            return List.of();
        }
        AuthTenant tenant = tenantRepository.findById(tenantId);
        if (tenant == null || !tenant.getApplication().getId().equals(app.getId())) {
            return List.of();
        }
        return List.of(toTenantResponse(tenant));
    }

    @Transactional
    public UserTenantSummaryResponse createUserWithAccess(CreateUserAccessRequest request) {
        AuthApplication app = findActiveApplication(request.appCode());
        AuthTenant tenant = resolveAndAuthorizeTargetTenant(app, request.tenantCode());

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
            throw BusinessException.conflict("EMAIL_ALREADY_REGISTERED", "El email ya se encuentra registrado");
        }

        String normalizedUsername = trimToNull(request.username());
        if (normalizedUsername != null && userRepository.findByUsernameIgnoreCase(normalizedUsername).isPresent()) {
            throw BusinessException.conflict("USERNAME_ALREADY_REGISTERED", "El nombre de usuario ya esta en uso");
        }

        List<AuthRole> roles = resolveRoles(app.getId(), tenant != null ? tenant.getId() : null, request.roleCodes());

        AuthUser user = createUserEntity(
                normalizedEmail,
                normalizedUsername,
                request.fullName(),
                request.documentType(),
                request.documentNumber(),
                request.phone(),
                request.password(),
                request.mustChangePassword()
        );
        userRepository.persistAndFlush(user);

        AuthUserTenantAccess access = new AuthUserTenantAccess();
        access.setUser(user);
        access.setApplication(app);
        access.setTenant(tenant);
        access.setDefaultAccess(true);
        access.setStatus(AccessStatus.ACTIVE);
        access.setGrantedBy(authContext.getUserId());
        userTenantAccessRepository.persistAndFlush(access);

        for (AuthRole role : roles) {
            userTenantRoleRepository.persist(new AuthUserTenantRole(access, role));
        }
        entityManager.flush();

        auditService.record(
                "USER_CREATED",
                user.getId(),
                app.getCode(),
                tenant != null ? tenant.getId() : null,
                user.getEmail(),
                null,
                "Created by userId=" + authContext.getUserId()
        );

        return buildUserSummary(access);
    }

    @Transactional
    public UserTenantSummaryResponse grantTenantAccess(Long userId, GrantTenantAccessRequest request) {
        AuthApplication app = findActiveApplication(request.appCode());
        AuthTenant tenant = resolveAndAuthorizeTargetTenant(app, request.tenantCode());
        if (tenant == null) {
            throw BusinessException.badRequest("TENANT_REQUIRED", "El codigo de negocio (tenantCode) es obligatorio");
        }

        AuthUser user = userRepository.findByIdOptional(userId)
                .orElseThrow(() -> BusinessException.notFound("USER_NOT_FOUND", "Usuario no encontrado"));

        if (userTenantAccessRepository.findAnyByUserAppAndTenant(user.getId(), app.getId(), tenant.getId()).isPresent()) {
            throw BusinessException.conflict("ACCESS_ALREADY_EXISTS", "El usuario ya posee acceso configurado en este negocio");
        }

        List<AuthRole> roles = resolveRoles(app.getId(), tenant.getId(), request.roleCodes());

        if (request.defaultAccess()) {
            userTenantAccessRepository.listActiveByUserAndApp(user.getId(), app.getId())
                    .forEach(existing -> existing.setDefaultAccess(false));
        }

        AuthUserTenantAccess access = new AuthUserTenantAccess();
        access.setUser(user);
        access.setApplication(app);
        access.setTenant(tenant);
        access.setDefaultAccess(request.defaultAccess());
        access.setStatus(AccessStatus.ACTIVE);
        access.setGrantedBy(authContext.getUserId());
        userTenantAccessRepository.persistAndFlush(access);

        for (AuthRole role : roles) {
            userTenantRoleRepository.persist(new AuthUserTenantRole(access, role));
        }
        entityManager.flush();

        auditService.record(
                "TENANT_ACCESS_GRANTED",
                user.getId(),
                app.getCode(),
                tenant.getId(),
                user.getEmail(),
                null,
                "Granted by userId=" + authContext.getUserId()
        );

        return buildUserSummary(access);
    }

    public List<UserTenantSummaryResponse> listTenantUsers(Long tenantId) {
        AuthTenant tenant = tenantRepository.findByIdOptional(tenantId)
                .orElseThrow(() -> BusinessException.notFound("TENANT_NOT_FOUND", "Negocio no encontrado"));
        verifyTenantScope(tenant);

        return userTenantAccessRepository.listByTenantId(tenant.getId()).stream()
                .map(this::buildUserSummary)
                .toList();
    }

    @Transactional
    public UserTenantSummaryResponse updateUserRolesInTenant(Long tenantId, Long userId, UpdateUserRolesRequest request) {
        AuthTenant tenant = tenantRepository.findByIdOptional(tenantId)
                .orElseThrow(() -> BusinessException.notFound("TENANT_NOT_FOUND", "Negocio no encontrado"));
        verifyTenantScope(tenant);

        AuthUserTenantAccess access = userTenantAccessRepository
                .findActiveByUserAppAndTenant(userId, tenant.getApplication().getId(), tenant.getId())
                .orElseThrow(() -> BusinessException.notFound("ACCESS_NOT_FOUND", "El usuario no tiene acceso activo en este negocio"));

        List<AuthRole> newRoles = resolveRoles(tenant.getApplication().getId(), tenant.getId(), request.roleCodes());

        userTenantRoleRepository.deleteByAccessId(access.getId());
        entityManager.flush();

        for (AuthRole role : newRoles) {
            userTenantRoleRepository.persist(new AuthUserTenantRole(access, role));
        }

        AuthUser targetUser = access.getUser();
        targetUser.setTokenVersion(targetUser.getTokenVersion() + 1);
        entityManager.flush();

        auditService.record(
                "ROLES_UPDATED",
                targetUser.getId(),
                tenant.getApplication().getCode(),
                tenant.getId(),
                targetUser.getEmail(),
                null,
                "Roles updated to " + request.roleCodes()
        );

        return buildUserSummary(access);
    }

    @Transactional
    public UserTenantSummaryResponse updateUserStatusInTenant(Long tenantId, Long userId, UpdateUserStatusRequest request) {
        if (request.status() != UserStatus.ACTIVE && request.status() != UserStatus.SUSPENDED) {
            throw BusinessException.badRequest("INVALID_USER_STATUS", "Solo se permite cambiar el estado a ACTIVE o SUSPENDED");
        }

        AuthTenant tenant = tenantRepository.findByIdOptional(tenantId)
                .orElseThrow(() -> BusinessException.notFound("TENANT_NOT_FOUND", "Negocio no encontrado"));
        verifyTenantScope(tenant);

        AuthUserTenantAccess access = userTenantAccessRepository
                .findAnyByUserAppAndTenant(userId, tenant.getApplication().getId(), tenant.getId())
                .orElseThrow(() -> BusinessException.notFound("ACCESS_NOT_FOUND", "El usuario no pertenece a este negocio"));

        AuthUser targetUser = access.getUser();
        if (targetUser.getId().equals(authContext.getUserId()) && request.status() == UserStatus.SUSPENDED) {
            throw BusinessException.badRequest("CANNOT_SUSPEND_SELF", "No puedes suspender tu propia cuenta");
        }

        targetUser.setStatus(request.status());
        targetUser.setTokenVersion(targetUser.getTokenVersion() + 1);
        userRepository.persist(targetUser);

        if (request.status() == UserStatus.SUSPENDED) {
            refreshTokenService.revokeAllForUser(targetUser.getId(), "ADMIN_USER_SUSPENDED");
        }
        entityManager.flush();

        auditService.record(
                "USER_STATUS_UPDATED",
                targetUser.getId(),
                tenant.getApplication().getCode(),
                tenant.getId(),
                targetUser.getEmail(),
                null,
                "Status updated to " + request.status() + " by userId=" + authContext.getUserId()
        );

        return buildUserSummary(access);
    }

    @Transactional
    public UserTenantSummaryResponse updatePermissionOverrides(Long tenantId, Long userId, UpdatePermissionOverridesRequest request) {
        AuthTenant tenant = tenantRepository.findByIdOptional(tenantId)
                .orElseThrow(() -> BusinessException.notFound("TENANT_NOT_FOUND", "Negocio no encontrado"));
        verifyTenantScope(tenant);

        AuthUserTenantAccess access = userTenantAccessRepository
                .findActiveByUserAppAndTenant(userId, tenant.getApplication().getId(), tenant.getId())
                .orElseThrow(() -> BusinessException.notFound("ACCESS_NOT_FOUND", "El usuario no tiene acceso activo en este negocio"));

        userPermissionOverrideRepository.deleteByAccessId(access.getId());
        entityManager.flush();

        Map<Long, AuthUserPermissionOverride> deduped = new LinkedHashMap<>();
        for (UpdatePermissionOverridesRequest.OverrideEntry entry : request.overrides()) {
            AuthPermission perm = permissionRepository
                    .findByAppIdAndCode(tenant.getApplication().getId(), entry.permissionCode())
                    .orElseThrow(() -> BusinessException.notFound("PERMISSION_NOT_FOUND", "Permiso no encontrado: " + entry.permissionCode()));
            if (!perm.isActive()) {
                throw BusinessException.badRequest("PERMISSION_INACTIVE", "Permiso inactivo: " + perm.getCode());
            }
            deduped.put(perm.getId(), new AuthUserPermissionOverride(
                    access,
                    perm,
                    entry.effect(),
                    trimToNull(entry.reason()),
                    authContext.getUserId()
            ));
        }

        for (AuthUserPermissionOverride ov : deduped.values()) {
            userPermissionOverrideRepository.persist(ov);
        }

        AuthUser targetUser = access.getUser();
        targetUser.setTokenVersion(targetUser.getTokenVersion() + 1);
        entityManager.flush();

        auditService.record(
                "PERMISSIONS_OVERRIDDEN",
                targetUser.getId(),
                tenant.getApplication().getCode(),
                tenant.getId(),
                targetUser.getEmail(),
                null,
                "Overrides updated (" + deduped.size() + " entries)"
        );

        return buildUserSummary(access);
    }

    @Transactional
    public void resetTemporaryPassword(Long userId, ResetTempPasswordRequest request) {
        AuthUser targetUser = userRepository.findByIdOptional(userId)
                .orElseThrow(() -> BusinessException.notFound("USER_NOT_FOUND", "Usuario no encontrado"));

        verifyUserManagePermission(targetUser);

        boolean requireChange = request.mustChangePassword() == null || request.mustChangePassword();
        targetUser.setPasswordHash(passwordHasher.hash(request.temporaryPassword().trim()));
        targetUser.setMustChangePassword(requireChange);
        targetUser.setFailedAttempts(0);
        targetUser.setLockedUntil(null);
        targetUser.setTokenVersion(targetUser.getTokenVersion() + 1);
        userRepository.persist(targetUser);

        refreshTokenService.revokeAllForUser(targetUser.getId(), "ADMIN_TEMP_PASSWORD_RESET");

        auditService.record(
                "ADMIN_TEMP_PASSWORD_RESET",
                targetUser.getId(),
                authContext.getAppCode(),
                authContext.getTenantInternalId(),
                targetUser.getEmail(),
                null,
                "Reset by userId=" + authContext.getUserId() + " mustChangePassword=" + requireChange
        );
    }

    @Transactional
    public void unlockUser(Long userId) {
        AuthUser targetUser = userRepository.findByIdOptional(userId)
                .orElseThrow(() -> BusinessException.notFound("USER_NOT_FOUND", "Usuario no encontrado"));

        verifyUserManagePermission(targetUser);

        targetUser.setFailedAttempts(0);
        targetUser.setLockedUntil(null);
        userRepository.persist(targetUser);

        auditService.record(
                "USER_UNLOCKED",
                targetUser.getId(),
                authContext.getAppCode(),
                authContext.getTenantInternalId(),
                targetUser.getEmail(),
                null,
                "Unlocked by userId=" + authContext.getUserId()
        );
    }

    @Transactional
    public ApplicationCatalogResponse.RoleDto createCustomRole(CreateRoleRequest request) {
        AuthApplication app = findActiveApplication(request.appCode());
        AuthTenant tenant = resolveAndAuthorizeTargetTenant(app, request.tenantCode());
        if (tenant == null && !isPlatformAdmin()) {
            throw BusinessException.forbidden("FORBIDDEN", "Solo ADMIN_PLATAFORMA puede crear roles globales");
        }

        String normalizedCode = request.code().trim().toUpperCase(Locale.ROOT);
        Long tenantId = tenant != null ? tenant.getId() : null;
        if (roleRepository.existsTenantRoleCode(app.getId(), tenantId, normalizedCode)) {
            throw BusinessException.conflict("ROLE_ALREADY_EXISTS", "Ya existe un rol con codigo " + normalizedCode);
        }

        List<AuthPermission> permissions = permissionRepository.findByAppIdAndCodes(app.getId(), request.permissionCodes());
        if (permissions.size() != request.permissionCodes().stream().map(c -> c.trim().toUpperCase(Locale.ROOT)).collect(Collectors.toSet()).size()) {
            throw BusinessException.badRequest("INVALID_PERMISSION_CODE", "Uno o mas codigos de permiso no existen en la aplicacion");
        }

        AuthRole role = new AuthRole();
        role.setApplication(app);
        role.setTenant(tenant);
        role.setCode(normalizedCode);
        role.setName(request.name().trim());
        role.setDescription(trimToNull(request.description()));
        role.setSystem(false);
        role.setActive(true);
        roleRepository.persistAndFlush(role);

        Set<String> assignedCodes = new LinkedHashSet<>();
        for (AuthPermission perm : permissions) {
            rolePermissionRepository.persist(new AuthRolePermission(role, perm));
            assignedCodes.add(perm.getCode());
        }
        entityManager.flush();

        return new ApplicationCatalogResponse.RoleDto(
                role.getId(),
                role.getCode(),
                role.getName(),
                role.getDescription(),
                role.isSystem(),
                tenantId,
                assignedCodes
        );
    }

    @Transactional
    public ApplicationCatalogResponse.RoleDto updateCustomRole(Long roleId, UpdateRoleRequest request) {
        AuthRole role = roleRepository.findByIdOptional(roleId)
                .orElseThrow(() -> BusinessException.notFound("ROLE_NOT_FOUND", "Rol no encontrado: " + roleId));

        if (PLATFORM_ADMIN_ROLE.equalsIgnoreCase(role.getCode())) {
            throw BusinessException.forbidden("SYSTEM_ROLE_IMMUTABLE", "El rol ADMIN_PLATAFORMA no puede modificarse");
        }

        if (role.isSystem() && !isPlatformAdmin()) {
            throw BusinessException.forbidden("SYSTEM_ROLE_IMMUTABLE", "Solo ADMIN_PLATAFORMA puede modificar roles plantilla del sistema");
        }

        if (role.getTenant() == null) {
            if (!isPlatformAdmin()) {
                throw BusinessException.forbidden("FORBIDDEN", "Solo ADMIN_PLATAFORMA puede modificar roles globales");
            }
        } else {
            verifyTenantScope(role.getTenant());
        }

        Set<String> normalizedCodes = request.permissionCodes().stream()
                .map(c -> c.trim().toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
        List<AuthPermission> permissions = permissionRepository.findByAppIdAndCodes(role.getApplication().getId(), normalizedCodes);
        if (permissions.size() != normalizedCodes.size()) {
            throw BusinessException.badRequest("INVALID_PERMISSION_CODE", "Uno o mas codigos de permiso no existen en la aplicacion");
        }

        role.setName(request.name().trim());
        role.setDescription(trimToNull(request.description()));
        roleRepository.persist(role);

        // Diff sobre entidades existentes para evitar conflictos de @MapsId / cache L1
        Map<Long, AuthPermission> targetById = new LinkedHashMap<>();
        for (AuthPermission perm : permissions) {
            targetById.put(perm.getId(), perm);
        }

        List<AuthRolePermission> existingMappings = rolePermissionRepository.list("role.id = ?1", role.getId());
        Set<Long> existingPermIds = new LinkedHashSet<>();
        for (AuthRolePermission mapping : existingMappings) {
            Long permId = mapping.getPermission().getId();
            if (!targetById.containsKey(permId)) {
                rolePermissionRepository.delete(mapping);
            } else {
                existingPermIds.add(permId);
            }
        }
        entityManager.flush();

        Set<String> assignedCodes = new LinkedHashSet<>();
        for (AuthPermission perm : targetById.values()) {
            if (!existingPermIds.contains(perm.getId())) {
                rolePermissionRepository.persist(new AuthRolePermission(role, perm));
            }
            assignedCodes.add(perm.getCode());
        }

        Set<Long> affectedUserIds = new LinkedHashSet<>();
        for (AuthUserTenantRole utr : userTenantRoleRepository.listByRoleId(role.getId())) {
            AuthUser user = utr.getAccess().getUser();
            if (affectedUserIds.add(user.getId())) {
                user.setTokenVersion(user.getTokenVersion() + 1);
                userRepository.persist(user);
            }
        }
        entityManager.flush();

        Long tenantId = role.getTenant() != null ? role.getTenant().getId() : null;
        auditService.record(
                "ROLE_UPDATED",
                authContext.getUserId(),
                role.getApplication().getCode(),
                tenantId,
                role.getCode(),
                null,
                "Updated role permissions (" + assignedCodes.size() + " permissions, " + affectedUserIds.size() + " users bumped)"
        );

        return new ApplicationCatalogResponse.RoleDto(
                role.getId(),
                role.getCode(),
                role.getName(),
                role.getDescription(),
                role.isSystem(),
                tenantId,
                assignedCodes
        );
    }

    public ApplicationCatalogResponse getApplicationCatalog(String appCode, String tenantCode) {
        AuthApplication app = findActiveApplication(appCode);
        Long tenantId = null;
        if (tenantCode != null && !tenantCode.isBlank()) {
            tenantId = tenantRepository.findByAppIdAndCode(app.getId(), tenantCode)
                    .map(AuthTenant::getId)
                    .orElseThrow(() -> BusinessException.notFound("TENANT_NOT_FOUND", "Negocio no encontrado: " + tenantCode));
        }

        List<AuthModule> modules = moduleRepository.listActiveByApplication(app.getId());
        List<AuthPermission> permissions = permissionRepository.listActiveByApplication(app.getId());

        Map<Long, List<ApplicationCatalogResponse.PermissionDto>> permsByModule = new LinkedHashMap<>();
        for (AuthPermission p : permissions) {
            permsByModule
                    .computeIfAbsent(p.getModule().getId(), k -> new ArrayList<>())
                    .add(new ApplicationCatalogResponse.PermissionDto(p.getCode(), p.getName(), p.getDescription()));
        }

        List<ApplicationCatalogResponse.ModuleDto> moduleDtos = modules.stream()
                .map(m -> new ApplicationCatalogResponse.ModuleDto(
                        m.getCode(),
                        m.getName(),
                        m.getDescription(),
                        permsByModule.getOrDefault(m.getId(), List.of())
                ))
                .toList();

        List<AuthRole> roles = roleRepository.listAvailableForApplication(app.getId(), tenantId);
        List<Long> roleIds = roles.stream().map(AuthRole::getId).toList();
        List<AuthRolePermission> rolePerms = rolePermissionRepository.listByRoleIds(roleIds);

        Map<Long, Set<String>> permsByRole = new LinkedHashMap<>();
        for (AuthRolePermission rp : rolePerms) {
            permsByRole.computeIfAbsent(rp.getRole().getId(), k -> new LinkedHashSet<>())
                    .add(rp.getPermission().getCode());
        }

        List<ApplicationCatalogResponse.RoleDto> roleDtos = roles.stream()
                .map(r -> new ApplicationCatalogResponse.RoleDto(
                        r.getId(),
                        r.getCode(),
                        r.getName(),
                        r.getDescription(),
                        r.isSystem(),
                        r.getTenant() != null ? r.getTenant().getId() : null,
                        permsByRole.getOrDefault(r.getId(), Set.of())
                ))
                .toList();

        return new ApplicationCatalogResponse(app.getCode(), app.getName(), moduleDtos, roleDtos);
    }

    private AuthApplication findActiveApplication(String appCode) {
        AuthApplication app = applicationRepository.findByCode(appCode)
                .orElseThrow(() -> BusinessException.notFound("APP_NOT_FOUND", "Aplicacion no registrada: " + appCode));
        if (!app.isActive()) {
            throw BusinessException.forbidden("APP_INACTIVE", "La aplicacion se encuentra deshabilitada");
        }
        return app;
    }

    private AuthTenant resolveAndAuthorizeTargetTenant(AuthApplication app, String tenantCode) {
        if (tenantCode == null || tenantCode.isBlank()) {
            if (!isPlatformAdmin()) {
                Long callerTenantId = authContext.getTenantInternalId();
                if (callerTenantId == null) {
                    throw BusinessException.forbidden("TENANT_REQUIRED", "Debe especificar el negocio");
                }
                AuthTenant callerTenant = tenantRepository.findByIdOptional(callerTenantId)
                        .orElseThrow(() -> BusinessException.notFound("TENANT_NOT_FOUND", "Negocio no encontrado"));
                if (!callerTenant.getApplication().getId().equals(app.getId())) {
                    throw BusinessException.forbidden("TENANT_APP_MISMATCH", "El negocio no pertenece a la aplicacion indicada");
                }
                return callerTenant;
            }
            return null;
        }

        AuthTenant tenant = tenantRepository.findByAppIdAndCode(app.getId(), tenantCode)
                .orElseThrow(() -> BusinessException.notFound("TENANT_NOT_FOUND", "Negocio no encontrado: " + tenantCode));
        if (!tenant.isActive()) {
            throw BusinessException.forbidden("TENANT_INACTIVE", "El negocio se encuentra inactivo");
        }
        verifyTenantScope(tenant);
        return tenant;
    }

    private void verifyTenantScope(AuthTenant targetTenant) {
        if (isPlatformAdmin()) {
            return;
        }
        Long callerTenantId = authContext.getTenantInternalId();
        if (callerTenantId == null || !callerTenantId.equals(targetTenant.getId())) {
            throw BusinessException.forbidden(
                    "TENANT_ACCESS_DENIED",
                    "No tiene permisos para administrar usuarios o roles de otro negocio"
            );
        }
    }

    private void verifyUserManagePermission(AuthUser targetUser) {
        if (isPlatformAdmin()) {
            return;
        }
        Long callerTenantId = authContext.getTenantInternalId();
        String appCode = authContext.getAppCode();
        if (callerTenantId == null || appCode == null) {
            throw BusinessException.forbidden("TENANT_ACCESS_DENIED", "Contexto de negocio no valido");
        }
        AuthApplication app = findActiveApplication(appCode);
        boolean belongsToCallerTenant = userTenantAccessRepository
                .findActiveByUserAppAndTenant(targetUser.getId(), app.getId(), callerTenantId)
                .isPresent();
        if (!belongsToCallerTenant) {
            throw BusinessException.forbidden("TENANT_ACCESS_DENIED", "El usuario no pertenece a su negocio");
        }
    }

    private void requirePlatformAdmin() {
        if (!isPlatformAdmin()) {
            throw BusinessException.forbidden("PLATFORM_ADMIN_REQUIRED", "Accion reservada para ADMIN_PLATAFORMA");
        }
    }

    private boolean isPlatformAdmin() {
        return authContext.hasRole(PLATFORM_ADMIN_ROLE);
    }

    private List<AuthRole> resolveRoles(Long appId, Long tenantId, Set<String> roleCodes) {
        List<AuthRole> resolved = new ArrayList<>();
        for (String rawCode : roleCodes) {
            String normalized = rawCode.trim().toUpperCase(Locale.ROOT);
            if (PLATFORM_ADMIN_ROLE.equals(normalized) && !isPlatformAdmin() && userRepository.count() > 0) {
                throw BusinessException.forbidden("ROLE_ASSIGNMENT_FORBIDDEN", "No puede asignar el rol " + PLATFORM_ADMIN_ROLE);
            }
            AuthRole role = roleRepository.findAvailableRoleByCode(appId, tenantId, normalized)
                    .orElseThrow(() -> BusinessException.notFound("ROLE_NOT_FOUND", "Rol no encontrado: " + normalized));
            resolved.add(role);
        }
        return resolved;
    }

    private AuthUser createUserEntity(
            String email,
            String username,
            String fullName,
            String documentType,
            String documentNumber,
            String phone,
            String rawPassword,
            boolean mustChangePassword
    ) {
        AuthUser user = new AuthUser();
        user.setEmail(email.trim().toLowerCase(Locale.ROOT));
        user.setUsername(username != null ? username.trim().toLowerCase(Locale.ROOT) : null);
        user.setFullName(fullName.trim().toUpperCase(Locale.ROOT));
        user.setDocumentType(trimToNull(documentType));
        user.setDocumentNumber(trimToNull(documentNumber));
        user.setPhone(trimToNull(phone));
        user.setPasswordHash(passwordHasher.hash(rawPassword.trim()));
        user.setMustChangePassword(mustChangePassword);
        user.setStatus(UserStatus.ACTIVE);
        return user;
    }

    private UserTenantSummaryResponse buildUserSummary(AuthUserTenantAccess access) {
        AuthUser user = access.getUser();
        PermissionResolverService.ResolvedAccess resolved = permissionResolverService.resolve(access);
        List<UserTenantSummaryResponse.OverrideSummary> overrides = userPermissionOverrideRepository
                .listByAccessId(access.getId()).stream()
                .map(o -> new UserTenantSummaryResponse.OverrideSummary(
                        o.getPermission().getCode(),
                        o.getEffect().name(),
                        o.getReason()
                ))
                .toList();

        boolean isLocked = user.getLockedUntil() != null
                && user.getLockedUntil().isAfter(java.time.OffsetDateTime.now());

        return new UserTenantSummaryResponse(
                access.getId(),
                user.getId(),
                user.getPublicId(),
                user.getEmail(),
                user.getUsername(),
                user.getFullName(),
                user.getDocumentNumber(),
                user.getPhone(),
                user.getStatus().name(),
                user.isMustChangePassword(),
                isLocked,
                resolved.roles(),
                resolved.permissions(),
                overrides
        );
    }

    private TenantResponse toTenantResponse(AuthTenant tenant) {
        return new TenantResponse(
                tenant.getId(),
                tenant.getApplication().getCode(),
                tenant.getCode(),
                tenant.getName(),
                tenant.getBusinessType(),
                tenant.getExternalBusinessId(),
                tenant.isActive()
        );
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
