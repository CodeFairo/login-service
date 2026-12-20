package org.andextech.login.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record SwitchTenantRequest(
        @NotBlank(message = "El codigo de negocio (tenantCode) es obligatorio")
        String tenantCode,

        String refreshToken
) {
}
