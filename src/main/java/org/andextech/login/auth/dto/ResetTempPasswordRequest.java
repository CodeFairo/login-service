package org.andextech.login.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetTempPasswordRequest(
        @NotBlank(message = "La contrasena temporal es obligatoria")
        @Size(min = 4, max = 100, message = "La contrasena temporal debe tener entre 4 y 100 caracteres")
        String temporaryPassword
) {
}
