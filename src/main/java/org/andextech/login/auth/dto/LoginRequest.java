package org.andextech.login.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "El identificador (email o usuario) es obligatorio")
        String identifier,

        @NotBlank(message = "La contrasena es obligatoria")
        String password,

        @NotBlank(message = "El codigo de aplicacion es obligatorio")
        String appCode,

        String tenantCode
) {
}
