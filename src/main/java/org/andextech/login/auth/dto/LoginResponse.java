package org.andextech.login.auth.dto;

import java.util.List;
import java.util.Set;

public record LoginResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        UserSummary user,
        TenantSummary activeTenant,
        List<TenantSummary> availableTenants,
        Set<String> roles,
        Set<String> permissions
) {
    public record UserSummary(
            Long id,
            String publicId,
            String email,
            String username,
            String fullName,
            String documentNumber,
            String phone
    ) {
    }

    public record TenantSummary(
            Long id,
            String code,
            String name,
            String businessType,
            String externalBusinessId,
            boolean defaultAccess
    ) {
    }
}
