package org.andextech.login.auth.service;

import io.smallrye.jwt.auth.principal.JWTParser;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.json.JsonNumber;
import jakarta.transaction.Transactional;
import org.andextech.login.access.model.AuthApplication;
import org.andextech.login.access.model.AuthTenant;
import org.andextech.login.access.model.AuthUserTenantAccess;
import org.andextech.login.access.repository.ApplicationRepository;
import org.andextech.login.access.repository.UserTenantAccessRepository;
import org.andextech.login.access.service.PermissionResolverService;
import org.andextech.login.auth.dto.ChangePasswordRequest;
import org.andextech.login.auth.dto.ChangeTemporaryPasswordRequest;
import org.andextech.login.auth.dto.LoginRequest;
import org.andextech.login.auth.dto.LoginResponse;
import org.andextech.login.auth.dto.RefreshTokenRequest;
import org.andextech.login.auth.dto.SwitchTenantRequest;
import org.andextech.login.security.AuthContext;
import org.andextech.login.shared.audit.SecurityAuditService;
import org.andextech.login.shared.exception.BusinessException;
import org.andextech.login.token.service.JwtTokenService;
import org.andextech.login.token.service.RefreshTokenService;
import org.andextech.login.user.model.AuthUser;
import org.andextech.login.user.model.UserStatus;
import org.andextech.login.user.repository.UserRepository;
import org.andextech.login.user.service.LoginAttemptService;
import org.andextech.login.user.service.PasswordHasher;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@ApplicationScoped
public class AuthenticationService {

    @Inject
    UserRepository userRepository;

    @Inject
    ApplicationRepository applicationRepository;

    @Inject
    UserTenantAccessRepository userTenantAccessRepository;

    @Inject
    PermissionResolverService permissionResolverService;

    @Inject
    PasswordHasher passwordHasher;

    @Inject
    LoginAttemptService loginAttemptService;

    @Inject
    JwtTokenService jwtTokenService;

    @Inject
    RefreshTokenService refreshTokenService;

    @Inject
    SecurityAuditService auditService;

    @Inject
    JWTParser jwtParser;

    @Inject
    AuthContext authContext;

    @Transactional
    public LoginResponse login(LoginRequest request, String ipAddress, String userAgent) {
        AuthApplication app = applicationRepository.findByCode(request.appCode())
                .filter(AuthApplication::isActive)
                .orElseThrow(() -> BusinessException.notFound("APP_NOT_FOUND", "Aplicacion no disponible: " + request.appCode()));

        AuthUser user = userRepository.findByIdentifier(request.identifier())
                .orElseThrow(() -> {
                    auditService.record("LOGIN_FAIL", null, app.getCode(), null, request.identifier(), ipAddress, "User not found");
                    return BusinessException.unauthorized("INVALID_CREDENTIALS", "Credenciales invalidas");
                });

        if (user.getStatus() != UserStatus.ACTIVE) {
            auditService.record("LOGIN_FAIL", user.getId(), app.getCode(), null, user.getEmail(), ipAddress, "User status=" + user.getStatus());
            throw BusinessException.forbidden("USER_INACTIVE", "La cuenta de usuario no se encuentra activa");
        }

        if (user.getLockedUntil() != null) {
            OffsetDateTime now = OffsetDateTime.now();
            if (user.getLockedUntil().isAfter(now)) {
                long remainingMinutes = Math.max(1, Duration.between(now, user.getLockedUntil()).toMinutes() + 1);
                throw BusinessException.locked(
                        "ACCOUNT_LOCKED",
                        "Cuenta bloqueada temporalmente por intentos fallidos. Intente en " + remainingMinutes + " minutos.",
                        Map.of("lockedUntil", user.getLockedUntil().toString(), "remainingMinutes", remainingMinutes)
                );
            } else {
                loginAttemptService.clearExpiredLockout(user.getId());
                user.setFailedAttempts(0);
                user.setLockedUntil(null);
            }
        }

        if (!passwordHasher.matches(request.password(), user.getPasswordHash())) {
            LoginAttemptService.AttemptResult attempt = loginAttemptService.recordFailedAttempt(user.getId());
            if (attempt.locked()) {
                auditService.record("ACCOUNT_LOCKED", user.getId(), app.getCode(), null, user.getEmail(), ipAddress,
                        "Locked after " + attempt.failedAttempts() + " failed attempts");
                throw BusinessException.locked(
                        "ACCOUNT_LOCKED",
                        "Has superado el limite de intentos fallidos. Cuenta bloqueada por " + loginAttemptService.getLockoutMinutes() + " minutos.",
                        Map.of(
                                "failedAttempts", attempt.failedAttempts(),
                                "remainingAttempts", 0,
                                "lockedUntil", attempt.lockedUntil().toString()
                        )
                );
            }

            auditService.record("LOGIN_FAIL", user.getId(), app.getCode(), null, user.getEmail(), ipAddress,
                    "Wrong password; attempts=" + attempt.failedAttempts());
            throw BusinessException.unauthorized(
                    "INVALID_CREDENTIALS",
                    "Credenciales invalidas. Te quedan " + attempt.remainingAttempts() + " intentos.",
                    Map.of(
                            "failedAttempts", attempt.failedAttempts(),
                            "remainingAttempts", attempt.remainingAttempts(),
                            "maxAttempts", loginAttemptService.getMaxFailedAttempts()
                    )
            );
        }

        // Verifica que tenga acceso activo a la aplicacion antes de continuar
        List<AuthUserTenantAccess> accesses = listValidAccesses(user, app);
        if (accesses.isEmpty()) {
            throw BusinessException.forbidden("NO_APPLICATION_ACCESS", "El usuario no tiene acceso habilitado en " + app.getCode());
        }

        if (user.isMustChangePassword()) {
            String tempToken = jwtTokenService.generateTemporaryPasswordChangeToken(user, app.getCode());
            long expiresAtEpochMs = Instant.now().plusSeconds(jwtTokenService.getTempTokenTtlSeconds()).toEpochMilli();
            auditService.record("TEMP_PASSWORD_CHALLENGE", user.getId(), app.getCode(), null, user.getEmail(), ipAddress, "Must change temporary password");
            throw BusinessException.forbidden(
                    "PASSWORD_CHANGE_REQUIRED",
                    "Debe cambiar su contrasena temporal antes de ingresar",
                    Map.of(
                            "temporaryChangeToken", tempToken,
                            "tempTokenExpiresAtEpochMs", expiresAtEpochMs
                    )
            );
        }

        loginAttemptService.resetAttemptsOnSuccess(user.getId());

        AuthUserTenantAccess activeAccess = selectActiveAccess(accesses, request.tenantCode());
        String refreshToken = refreshTokenService.issueInitialToken(user, app, activeAccess.getTenant(), ipAddress, userAgent);

        auditService.record(
                "LOGIN_OK",
                user.getId(),
                app.getCode(),
                activeAccess.getTenant() != null ? activeAccess.getTenant().getId() : null,
                user.getEmail(),
                ipAddress,
                "Successful login"
        );

        return buildLoginResponse(user, app, activeAccess, accesses, refreshToken);
    }

    @Transactional
    public void changeTemporaryPassword(ChangeTemporaryPasswordRequest request, String ipAddress) {
        JsonWebToken tempJwt;
        try {
            tempJwt = jwtParser.parse(request.temporaryChangeToken().trim());
        } catch (Exception ex) {
            throw BusinessException.unauthorized("INVALID_TEMP_TOKEN", "Token temporal invalido o expirado");
        }

        String purpose = tempJwt.getClaim("purpose");
        if (!"TEMP_PASSWORD_CHANGE".equals(purpose)) {
            throw BusinessException.unauthorized("INVALID_TEMP_TOKEN", "Token temporal no valido");
        }

        AuthUser user = userRepository.findByIdentifier(request.identifier())
                .orElseThrow(() -> BusinessException.notFound("USER_NOT_FOUND", "Usuario no encontrado"));

        String tokenEmail = tempJwt.getName();
        if (tokenEmail == null || !tokenEmail.equalsIgnoreCase(user.getEmail())) {
            throw BusinessException.forbidden("TOKEN_USER_MISMATCH", "El token temporal no corresponde al usuario");
        }

        if (!user.isMustChangePassword()) {
            throw BusinessException.conflict("TEMP_PASSWORD_NOT_PENDING", "El usuario no tiene cambio de contrasena temporal pendiente");
        }

        Integer tokenTv = extractIntClaim(tempJwt.getClaim("tv"));
        if (tokenTv == null || tokenTv != user.getTokenVersion()) {
            throw BusinessException.unauthorized("INVALID_TEMP_TOKEN", "El token temporal ya fue utilizado o invalidado");
        }

        if (passwordHasher.matches(request.newPassword().trim(), user.getPasswordHash())) {
            throw BusinessException.badRequest("PASSWORD_REUSE_NOT_ALLOWED", "La nueva contrasena debe ser diferente a la temporal");
        }

        user.setPasswordHash(passwordHasher.hash(request.newPassword().trim()));
        user.setMustChangePassword(false);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.persist(user);

        auditService.record(
                "TEMP_PASSWORD_CHANGED",
                user.getId(),
                tempJwt.getClaim("app"),
                null,
                user.getEmail(),
                ipAddress,
                "Temporary password replaced"
        );
    }

    @Transactional
    public LoginResponse refresh(RefreshTokenRequest request, String ipAddress, String userAgent) {
        RefreshTokenService.RotationResult rotated = refreshTokenService.rotateToken(request.refreshToken(), ipAddress, userAgent);

        AuthUser user = rotated.user();
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw BusinessException.forbidden("USER_INACTIVE", "La cuenta de usuario no se encuentra activa");
        }

        AuthApplication app = rotated.application();
        if (!app.isActive()) {
            throw BusinessException.forbidden("APP_INACTIVE", "La aplicacion se encuentra inactiva");
        }

        List<AuthUserTenantAccess> accesses = listValidAccesses(user, app);
        if (accesses.isEmpty()) {
            throw BusinessException.forbidden("NO_APPLICATION_ACCESS", "El usuario ya no posee acceso a esta aplicacion");
        }

        Long targetTenantId = rotated.tenant() != null ? rotated.tenant().getId() : null;
        AuthUserTenantAccess activeAccess = accesses.stream()
                .filter(a -> Objects.equals(a.getTenant() != null ? a.getTenant().getId() : null, targetTenantId))
                .findFirst()
                .orElseThrow(() -> BusinessException.forbidden("TENANT_ACCESS_REVOKED", "El acceso al negocio fue revocado"));

        auditService.record(
                "REFRESH_ROTATED",
                user.getId(),
                app.getCode(),
                targetTenantId,
                user.getEmail(),
                ipAddress,
                "Access token refreshed"
        );

        return buildLoginResponse(user, app, activeAccess, accesses, rotated.newRefreshToken());
    }

    @Transactional
    public LoginResponse switchTenant(SwitchTenantRequest request, String ipAddress, String userAgent) {
        AuthUser user = getAuthenticatedUser();
        String appCode = authContext.getAppCode();
        AuthApplication app = applicationRepository.findByCode(appCode)
                .filter(AuthApplication::isActive)
                .orElseThrow(() -> BusinessException.notFound("APP_NOT_FOUND", "Aplicacion no disponible"));

        List<AuthUserTenantAccess> accesses = listValidAccesses(user, app);
        AuthUserTenantAccess targetAccess = accesses.stream()
                .filter(a -> a.getTenant() != null && a.getTenant().getCode().equalsIgnoreCase(request.tenantCode().trim()))
                .findFirst()
                .orElseThrow(() -> BusinessException.forbidden("TENANT_ACCESS_DENIED", "No tiene acceso activo al negocio " + request.tenantCode()));

        if (request.refreshToken() != null && !request.refreshToken().isBlank()) {
            refreshTokenService.revokeByRawToken(request.refreshToken(), "TENANT_SWITCH");
        }
        String newRefreshToken = refreshTokenService.issueInitialToken(user, app, targetAccess.getTenant(), ipAddress, userAgent);

        auditService.record(
                "TENANT_SWITCH",
                user.getId(),
                app.getCode(),
                targetAccess.getTenant().getId(),
                user.getEmail(),
                ipAddress,
                "Switched to tenant " + targetAccess.getTenant().getCode()
        );

        return buildLoginResponse(user, app, targetAccess, accesses, newRefreshToken);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request, String ipAddress) {
        AuthUser user = getAuthenticatedUser();

        if (!passwordHasher.matches(request.currentPassword(), user.getPasswordHash())) {
            throw BusinessException.unauthorized("INVALID_CURRENT_PASSWORD", "La contrasena actual es incorrecta");
        }

        if (passwordHasher.matches(request.newPassword().trim(), user.getPasswordHash())) {
            throw BusinessException.badRequest("PASSWORD_REUSE_NOT_ALLOWED", "La nueva contrasena debe ser diferente a la actual");
        }

        user.setPasswordHash(passwordHasher.hash(request.newPassword().trim()));
        user.setMustChangePassword(false);
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.persist(user);

        refreshTokenService.revokeAllForUser(user.getId(), "PASSWORD_CHANGED");

        auditService.record(
                "PASSWORD_CHANGED",
                user.getId(),
                authContext.getAppCode(),
                authContext.getTenantInternalId(),
                user.getEmail(),
                ipAddress,
                "User changed own password"
        );
    }

    @Transactional
    public void logout(String rawRefreshToken, String ipAddress) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokenService.revokeByRawToken(rawRefreshToken, "LOGOUT");
        }
        if (authContext.isAuthenticated()) {
            auditService.record(
                    "LOGOUT",
                    authContext.getUserId(),
                    authContext.getAppCode(),
                    authContext.getTenantInternalId(),
                    authContext.getIdentifier(),
                    ipAddress,
                    "Session closed"
            );
        }
    }

    @Transactional
    public void logoutAll(String ipAddress) {
        AuthUser user = getAuthenticatedUser();
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.persist(user);
        refreshTokenService.revokeAllForUser(user.getId(), "LOGOUT_ALL");

        auditService.record(
                "LOGOUT_ALL",
                user.getId(),
                authContext.getAppCode(),
                authContext.getTenantInternalId(),
                user.getEmail(),
                ipAddress,
                "All user sessions revoked"
        );
    }

    public LoginResponse getCurrentSessionProfile() {
        AuthUser user = getAuthenticatedUser();
        AuthApplication app = applicationRepository.findByCode(authContext.getAppCode())
                .orElseThrow(() -> BusinessException.notFound("APP_NOT_FOUND", "Aplicacion no encontrada"));

        List<AuthUserTenantAccess> accesses = listValidAccesses(user, app);
        Long activeTid = authContext.getTenantInternalId();
        AuthUserTenantAccess activeAccess = accesses.stream()
                .filter(a -> Objects.equals(a.getTenant() != null ? a.getTenant().getId() : null, activeTid))
                .findFirst()
                .orElseThrow(() -> BusinessException.forbidden("ACCESS_REVOKED", "El acceso actual fue revocado"));

        PermissionResolverService.ResolvedAccess resolved = permissionResolverService.resolve(activeAccess);
        return new LoginResponse(
                null,
                null,
                "Bearer",
                app.getAccessTokenTtlMinutes() * 60L,
                toUserSummary(user),
                toTenantSummary(activeAccess),
                toAvailableTenants(accesses),
                resolved.roles(),
                resolved.permissions()
        );
    }

    private AuthUser getAuthenticatedUser() {
        Long userId = authContext.getUserId();
        if (userId == null) {
            throw BusinessException.unauthorized("UNAUTHORIZED", "Usuario no autenticado");
        }
        return userRepository.findByIdOptional(userId)
                .orElseThrow(() -> BusinessException.unauthorized("USER_NOT_FOUND", "Usuario no encontrado"));
    }

    private List<AuthUserTenantAccess> listValidAccesses(AuthUser user, AuthApplication app) {
        return userTenantAccessRepository.listActiveByUserAndApp(user.getId(), app.getId()).stream()
                .filter(a -> a.getTenant() == null || a.getTenant().isActive())
                .toList();
    }

    private AuthUserTenantAccess selectActiveAccess(List<AuthUserTenantAccess> accesses, String requestedTenantCode) {
        if (requestedTenantCode != null && !requestedTenantCode.isBlank()) {
            String code = requestedTenantCode.trim();
            return accesses.stream()
                    .filter(a -> a.getTenant() != null && a.getTenant().getCode().equalsIgnoreCase(code))
                    .findFirst()
                    .orElseThrow(() -> BusinessException.forbidden("TENANT_ACCESS_DENIED", "El usuario no tiene acceso al negocio " + code));
        }

        return accesses.stream()
                .filter(AuthUserTenantAccess::isDefaultAccess)
                .findFirst()
                .orElse(accesses.get(0));
    }

    private LoginResponse buildLoginResponse(
            AuthUser user,
            AuthApplication app,
            AuthUserTenantAccess activeAccess,
            List<AuthUserTenantAccess> allAccesses,
            String refreshToken
    ) {
        PermissionResolverService.ResolvedAccess resolved = permissionResolverService.resolve(activeAccess);
        String accessToken = jwtTokenService.generateAccessToken(
                user,
                app,
                activeAccess.getTenant(),
                resolved.roles(),
                resolved.permissions()
        );

        return new LoginResponse(
                accessToken,
                refreshToken,
                "Bearer",
                app.getAccessTokenTtlMinutes() * 60L,
                toUserSummary(user),
                toTenantSummary(activeAccess),
                toAvailableTenants(allAccesses),
                resolved.roles(),
                resolved.permissions()
        );
    }

    private LoginResponse.UserSummary toUserSummary(AuthUser user) {
        return new LoginResponse.UserSummary(
                user.getId(),
                user.getPublicId(),
                user.getEmail(),
                user.getUsername(),
                user.getFullName(),
                user.getDocumentNumber(),
                user.getPhone()
        );
    }

    private LoginResponse.TenantSummary toTenantSummary(AuthUserTenantAccess access) {
        if (access.getTenant() == null) {
            return null;
        }
        AuthTenant t = access.getTenant();
        return new LoginResponse.TenantSummary(
                t.getId(),
                t.getCode(),
                t.getName(),
                t.getBusinessType(),
                t.getExternalBusinessId(),
                access.isDefaultAccess()
        );
    }

    private List<LoginResponse.TenantSummary> toAvailableTenants(List<AuthUserTenantAccess> accesses) {
        return accesses.stream()
                .filter(a -> a.getTenant() != null)
                .map(this::toTenantSummary)
                .toList();
    }

    private Integer extractIntClaim(Object claim) {
        if (claim instanceof JsonNumber jn) {
            return jn.intValue();
        }
        if (claim instanceof Number n) {
            return n.intValue();
        }
        if (claim != null) {
            return Integer.valueOf(claim.toString());
        }
        return null;
    }
}
