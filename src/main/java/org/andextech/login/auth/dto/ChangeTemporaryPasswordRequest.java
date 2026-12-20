package org.andextech.login.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangeTemporaryPasswordRequest(
        @NotBlank(message = "El token temporal es obligatorio")
        String temporaryChangeToken,

        @NotBlank(message = "El identificador es obligatorio")
        String identifier,

        @NotBlank(message = "La nueva contrasena es obligatoria")
        @Size(min = 6, max = 100, message = "La nueva contrasena debe tener entre 6 y 100 caracteres")
        String newPassword
) {
}
