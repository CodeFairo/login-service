package org.andextech.login.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateTenantRequest(
        @NotBlank(message = "El codigo de aplicacion es obligatorio")
        String appCode,

        @NotBlank(message = "El codigo del negocio es obligatorio")
        String code,

        @NotBlank(message = "El nombre del negocio es obligatorio")
        String name,

        @NotBlank(message = "El tipo de negocio es obligatorio")
        String businessType,

        String externalBusinessId
) {
}
