package org.andextech.login.token.repository;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import org.andextech.login.token.model.AuthRefreshToken;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class RefreshTokenRepository implements PanacheRepository<AuthRefreshToken> {

    public Optional<AuthRefreshToken> findByTokenHash(String tokenHash) {
        return find("tokenHash = ?1", tokenHash).firstResultOptional();
    }

    public List<AuthRefreshToken> listActiveByUserAndAppOrderByCreatedAsc(Long userId, Long appId) {
        return list(
                "user.id = ?1 and application.id = ?2 and revokedAt is null and expiresAt > ?3 order by createdAt asc",
                userId, appId, OffsetDateTime.now()
        );
    }

    public int revokeFamily(String familyId, String reason) {
        return update(
                "revokedAt = ?1, revokeReason = ?2 where familyId = ?3 and revokedAt is null",
                OffsetDateTime.now(), reason, familyId
        );
    }

    public int revokeAllActiveForUser(Long userId, String reason) {
        return update(
                "revokedAt = ?1, revokeReason = ?2 where user.id = ?3 and revokedAt is null",
                OffsetDateTime.now(), reason, userId
        );
    }
}
