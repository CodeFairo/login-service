package org.andextech.login.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record UpdateRoleRequest(
        @NotBlank(message = "El nombre del rol es obligatorio")
        String name,

        String description,

        @NotEmpty(message = "Debe asignar al menos un permiso")
        Set<String> permissionCodes
) {
}
