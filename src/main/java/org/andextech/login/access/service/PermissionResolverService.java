package org.andextech.login.access.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.andextech.login.access.model.AuthRole;
import org.andextech.login.access.model.AuthRolePermission;
import org.andextech.login.access.model.AuthUserPermissionOverride;
import org.andextech.login.access.model.AuthUserTenantAccess;
import org.andextech.login.access.model.AuthUserTenantRole;
import org.andextech.login.access.model.OverrideEffect;
import org.andextech.login.access.repository.RolePermissionRepository;
import org.andextech.login.access.repository.UserPermissionOverrideRepository;
import org.andextech.login.access.repository.UserTenantRoleRepository;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@ApplicationScoped
public class PermissionResolverService {

    @Inject
    UserTenantRoleRepository userTenantRoleRepository;

    @Inject
    RolePermissionRepository rolePermissionRepository;

    @Inject
    UserPermissionOverrideRepository userPermissionOverrideRepository;

    public ResolvedAccess resolve(AuthUserTenantAccess access) {
        List<AuthUserTenantRole> userRoles = userTenantRoleRepository.listByAccessId(access.getId());

        Set<String> roleCodes = new LinkedHashSet<>();
        List<Long> activeRoleIds = userRoles.stream()
                .map(AuthUserTenantRole::getRole)
                .filter(AuthRole::isActive)
                .peek(role -> roleCodes.add(role.getCode()))
                .map(AuthRole::getId)
                .toList();

        Set<String> effectivePermissions = new LinkedHashSet<>();
        if (!activeRoleIds.isEmpty()) {
            List<AuthRolePermission> rolePermissions = rolePermissionRepository.listByRoleIds(activeRoleIds);
            for (AuthRolePermission rp : rolePermissions) {
                if (rp.getPermission().isActive()) {
                    effectivePermissions.add(rp.getPermission().getCode());
                }
            }
        }

        List<AuthUserPermissionOverride> overrides = userPermissionOverrideRepository.listByAccessId(access.getId());
        for (AuthUserPermissionOverride ov : overrides) {
            if (!ov.getPermission().isActive()) {
                continue;
            }
            if (ov.getEffect() == OverrideEffect.GRANT) {
                effectivePermissions.add(ov.getPermission().getCode());
            }
        }
        for (AuthUserPermissionOverride ov : overrides) {
            if (ov.getEffect() == OverrideEffect.DENY) {
                effectivePermissions.remove(ov.getPermission().getCode());
            }
        }

        return new ResolvedAccess(roleCodes, effectivePermissions);
    }

    public record ResolvedAccess(Set<String> roles, Set<String> permissions) {
    }
}
