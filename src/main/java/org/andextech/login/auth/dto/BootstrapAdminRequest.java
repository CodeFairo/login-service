package org.andextech.login.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BootstrapAdminRequest(
        @NotBlank(message = "El codigo de aplicacion es obligatorio")
        String appCode,

        @NotBlank(message = "El email es obligatorio")
        @Email(message = "El email no tiene formato valido")
        String email,

        String username,

        @NotBlank(message = "El nombre completo es obligatorio")
        String fullName,

        @NotBlank(message = "La contrasena es obligatoria")
        @Size(min = 6, max = 100, message = "La contrasena debe tener entre 6 y 100 caracteres")
        String password,

        String phone
) {
}
