package org.andextech.login.auth.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record UpdateUserRolesRequest(
        @NotEmpty(message = "Debe asignar al menos un rol")
        Set<String> roleCodes
) {
}
