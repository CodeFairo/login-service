package org.andextech.login.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record CreateRoleRequest(
        @NotBlank(message = "El codigo de aplicacion es obligatorio")
        String appCode,

        String tenantCode,

        @NotBlank(message = "El codigo del rol es obligatorio")
        String code,

        @NotBlank(message = "El nombre del rol es obligatorio")
        String name,

        String description,

        @NotEmpty(message = "Debe asignar al menos un permiso")
        Set<String> permissionCodes
) {
}
