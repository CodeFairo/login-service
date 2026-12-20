package org.andextech.login.token.service;

import io.smallrye.jwt.build.Jwt;
import io.smallrye.jwt.build.JwtClaimsBuilder;
import jakarta.enterprise.context.ApplicationScoped;
import org.andextech.login.access.model.AuthApplication;
import org.andextech.login.access.model.AuthTenant;
import org.andextech.login.user.model.AuthUser;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Set;

@ApplicationScoped
public class JwtTokenService {

    @ConfigProperty(name = "login.jwt.issuer", defaultValue = "https://auth.andextech.org")
    String issuer;

    @ConfigProperty(name = "login.jwt.key-id", defaultValue = "andextech-auth-key-1")
    String keyId;

    @ConfigProperty(name = "login.security.temp-token-ttl-seconds", defaultValue = "180")
    long tempTokenTtlSeconds;

    public String generateAccessToken(
            AuthUser user,
            AuthApplication app,
            AuthTenant tenant,
            Set<String> roles,
            Set<String> permissions
    ) {
        JwtClaimsBuilder builder = Jwt.issuer(issuer)
                .subject(user.getPublicId())
                .upn(user.getEmail())
                .audience(app.getAudience())
                .groups(roles)
                .claim("uid", user.getId())
                .claim("app", app.getCode())
                .claim("fullName", user.getFullName())
                .claim("perms", new ArrayList<>(permissions))
                .claim("tv", user.getTokenVersion())
                .expiresIn(Duration.ofMinutes(app.getAccessTokenTtlMinutes()));

        if (tenant != null) {
            builder.claim("tid", tenant.getId());
            if (tenant.getExternalBusinessId() != null && !tenant.getExternalBusinessId().isBlank()) {
                builder.claim("tenantId", tenant.getExternalBusinessId());
            }
            builder.claim("tenantCode", tenant.getCode());
        }

        return builder.jws().keyId(keyId).sign();
    }

    public String generateTemporaryPasswordChangeToken(AuthUser user, String appCode) {
        return Jwt.issuer(issuer)
                .subject(user.getPublicId())
                .upn(user.getEmail())
                .audience(appCode)
                .claim("purpose", "TEMP_PASSWORD_CHANGE")
                .claim("uid", user.getId())
                .claim("app", appCode)
                .claim("tv", user.getTokenVersion())
                .expiresAt(Instant.now().plusSeconds(tempTokenTtlSeconds))
                .jws()
                .keyId(keyId)
                .sign();
    }

    public long getTempTokenTtlSeconds() {
        return tempTokenTtlSeconds;
    }
}
