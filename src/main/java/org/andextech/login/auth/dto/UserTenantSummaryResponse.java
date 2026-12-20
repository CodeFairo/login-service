package org.andextech.login.auth.dto;

import java.util.List;
import java.util.Set;

public record UserTenantSummaryResponse(
        Long accessId,
        Long userId,
        String publicId,
        String email,
        String username,
        String fullName,
        String documentNumber,
        String phone,
        String status,
        boolean mustChangePassword,
        boolean locked,
        Set<String> roles,
        Set<String> effectivePermissions,
        List<OverrideSummary> overrides
) {
    public record OverrideSummary(
            String permissionCode,
            String effect,
            String reason
    ) {
    }
}
