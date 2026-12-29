package org.andextech.login.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetTempPasswordRequest(
        @NotBlank(message = "La nueva contrasena es obligatoria")
        @Size(min = 4, max = 100, message = "La contrasena debe tener entre 4 y 100 caracteres")
        String temporaryPassword,

        Boolean mustChangePassword
) {
}
