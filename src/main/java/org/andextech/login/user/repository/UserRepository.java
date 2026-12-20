package org.andextech.login.user.repository;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import org.andextech.login.user.model.AuthUser;
import org.andextech.login.user.model.UserStatus;

import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class UserRepository implements PanacheRepository<AuthUser> {

    public Optional<AuthUser> findByIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return Optional.empty();
        }
        String normalized = identifier.trim().toLowerCase(Locale.ROOT);
        return find("lower(email) = ?1 or lower(username) = ?1", normalized).firstResultOptional();
    }

    public Optional<AuthUser> findByEmailIgnoreCase(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        return find("lower(email) = ?1", email.trim().toLowerCase(Locale.ROOT)).firstResultOptional();
    }

    public Optional<AuthUser> findByUsernameIgnoreCase(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return find("lower(username) = ?1", username.trim().toLowerCase(Locale.ROOT)).firstResultOptional();
    }

    public Optional<TokenValidationState> findTokenValidationState(Long userId) {
        return find("id = ?1", userId)
                .firstResultOptional()
                .map(u -> new TokenValidationState(u.getTokenVersion(), u.getStatus()));
    }

    public record TokenValidationState(int tokenVersion, UserStatus status) {
    }
}
