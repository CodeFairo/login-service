package org.andextech.login.auth.dto;

import java.util.List;
import java.util.Set;

public record ApplicationCatalogResponse(
        String appCode,
        String appName,
        List<ModuleDto> modules,
        List<RoleDto> roles
) {
    public record ModuleDto(
            String code,
            String name,
            String description,
            List<PermissionDto> permissions
    ) {
    }

    public record PermissionDto(
            String code,
            String name,
            String description
    ) {
    }

    public record RoleDto(
            Long id,
            String code,
            String name,
            String description,
            boolean system,
            Long tenantId,
            Set<String> permissionCodes
    ) {
    }
}
