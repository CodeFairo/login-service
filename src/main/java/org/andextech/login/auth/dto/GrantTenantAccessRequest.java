package org.andextech.login.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record GrantTenantAccessRequest(
        @NotBlank(message = "El codigo de aplicacion es obligatorio")
        String appCode,

        @NotBlank(message = "El codigo del negocio es obligatorio")
        String tenantCode,

        @NotEmpty(message = "Debe asignar al menos un rol")
        Set<String> roleCodes,

        boolean defaultAccess
) {
}
