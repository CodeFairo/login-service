package org.andextech.login.auth.dto;

import jakarta.validation.constraints.NotNull;
import org.andextech.login.user.model.UserStatus;

public record UpdateUserStatusRequest(
        @NotNull(message = "El estado es obligatorio")
        UserStatus status
) {
}
