package org.andextech.login.auth.dto;

public record LogoutRequest(
        String refreshToken
) {
}
