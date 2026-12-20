package org.andextech.login.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record CreateUserAccessRequest(
        @NotBlank(message = "El codigo de aplicacion es obligatorio")
        String appCode,

        String tenantCode,

        @NotBlank(message = "El email es obligatorio")
        @Email(message = "El email no tiene formato valido")
        String email,

        String username,

        @NotBlank(message = "El nombre completo es obligatorio")
        String fullName,

        String documentType,
        String documentNumber,
        String phone,

        @NotBlank(message = "La contrasena es obligatoria")
        @Size(min = 4, max = 100, message = "La contrasena debe tener entre 4 y 100 caracteres")
        String password,

        boolean mustChangePassword,

        @NotEmpty(message = "Debe asignar al menos un rol")
        Set<String> roleCodes
) {
}
