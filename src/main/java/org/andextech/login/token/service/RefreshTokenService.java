package org.andextech.login.token.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.andextech.login.access.model.AuthApplication;
import org.andextech.login.access.model.AuthTenant;
import org.andextech.login.shared.audit.SecurityAuditService;
import org.andextech.login.shared.exception.BusinessException;
import org.andextech.login.token.model.AuthRefreshToken;
import org.andextech.login.token.repository.RefreshTokenRepository;
import org.andextech.login.user.model.AuthUser;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class RefreshTokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Inject
    RefreshTokenRepository refreshTokenRepository;

    @Inject
    RefreshTokenRevocationService revocationService;

    @Inject
    SecurityAuditService auditService;

    public String issueInitialToken(
            AuthUser user,
            AuthApplication application,
            AuthTenant tenant,
            String ipAddress,
            String userAgent
    ) {
        enforceSessionLimit(user, application);
        String familyId = UUID.randomUUID().toString();
        return persistNewToken(user, application, tenant, familyId, ipAddress, userAgent);
    }

    public RotationResult rotateToken(String rawRefreshToken, String ipAddress, String userAgent) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw BusinessException.unauthorized("INVALID_REFRESH_TOKEN", "Refresh token requerido");
        }

        String hash = sha256Hex(rawRefreshToken.trim());
        AuthRefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> BusinessException.unauthorized("INVALID_REFRESH_TOKEN", "Refresh token invalido"));

        if (existing.getRevokedAt() != null) {
            revocationService.revokeFamily(existing.getFamilyId(), "REUSE_DETECTED");
            auditService.record(
                    "REFRESH_REUSE_DETECTED",
                    existing.getUser().getId(),
                    existing.getApplication().getCode(),
                    existing.getTenant() != null ? existing.getTenant().getId() : null,
                    existing.getUser().getEmail(),
                    ipAddress,
                    "Family " + existing.getFamilyId() + " revoked due to token reuse"
            );
            throw BusinessException.unauthorized(
                    "REFRESH_TOKEN_REUSED",
                    "Refresh token ya utilizado. Todas las sesiones asociadas fueron revocadas por seguridad"
            );
        }

        if (existing.getExpiresAt().isBefore(OffsetDateTime.now())) {
            existing.setRevokedAt(OffsetDateTime.now());
            existing.setRevokeReason("EXPIRED");
            refreshTokenRepository.persist(existing);
            throw BusinessException.unauthorized("REFRESH_TOKEN_EXPIRED", "Refresh token expirado");
        }

        existing.setRevokedAt(OffsetDateTime.now());
        existing.setRevokeReason("ROTATED");
        refreshTokenRepository.persist(existing);

        String nextRawToken = persistNewToken(
                existing.getUser(),
                existing.getApplication(),
                existing.getTenant(),
                existing.getFamilyId(),
                ipAddress,
                userAgent
        );

        return new RotationResult(
                existing.getUser(),
                existing.getApplication(),
                existing.getTenant(),
                nextRawToken
        );
    }

    public void revokeByRawToken(String rawRefreshToken, String reason) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String hash = sha256Hex(rawRefreshToken.trim());
        refreshTokenRepository.findByTokenHash(hash)
                .ifPresent(rt -> refreshTokenRepository.revokeFamily(rt.getFamilyId(), reason));
    }

    public void revokeAllForUser(Long userId, String reason) {
        refreshTokenRepository.revokeAllActiveForUser(userId, reason);
    }

    private void enforceSessionLimit(AuthUser user, AuthApplication application) {
        int maxSessions = Math.max(1, application.getMaxActiveSessions());
        List<AuthRefreshToken> activeTokens = refreshTokenRepository
                .listActiveByUserAndAppOrderByCreatedAsc(user.getId(), application.getId());

        int toEvict = activeTokens.size() - maxSessions + 1;
        for (int i = 0; i < toEvict && i < activeTokens.size(); i++) {
            AuthRefreshToken oldest = activeTokens.get(i);
            refreshTokenRepository.revokeFamily(oldest.getFamilyId(), "MAX_SESSIONS_EXCEEDED");
        }
    }

    private String persistNewToken(
            AuthUser user,
            AuthApplication application,
            AuthTenant tenant,
            String familyId,
            String ipAddress,
            String userAgent
    ) {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        AuthRefreshToken token = new AuthRefreshToken();
        token.setTokenHash(sha256Hex(rawToken));
        token.setFamilyId(familyId);
        token.setUser(user);
        token.setApplication(application);
        token.setTenant(tenant);
        token.setIpAddress(truncate(ipAddress, 64));
        token.setUserAgent(truncate(userAgent, 255));
        token.setExpiresAt(OffsetDateTime.now().plusDays(application.getRefreshTokenTtlDays()));

        refreshTokenRepository.persist(token);
        return rawToken;
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    public record RotationResult(
            AuthUser user,
            AuthApplication application,
            AuthTenant tenant,
            String newRefreshToken
    ) {
    }
}
