package org.andextech.login.auth.dto;

public record TenantResponse(
        Long id,
        String appCode,
        String code,
        String name,
        String businessType,
        String externalBusinessId,
        boolean active
) {
}
