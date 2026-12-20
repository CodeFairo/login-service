package org.andextech.login.auth.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.andextech.login.access.model.OverrideEffect;

import java.util.List;

public record UpdatePermissionOverridesRequest(
        @NotNull(message = "La lista de overrides es obligatoria")
        List<@Valid OverrideEntry> overrides
) {
    public record OverrideEntry(
            @NotBlank(message = "El codigo de permiso es obligatorio")
            String permissionCode,

            @NotNull(message = "El efecto (GRANT o DENY) es obligatorio")
            OverrideEffect effect,

            String reason
    ) {
    }
}
