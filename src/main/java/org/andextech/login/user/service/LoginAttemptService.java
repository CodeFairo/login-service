package org.andextech.login.user.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.andextech.login.user.model.AuthUser;
import org.andextech.login.user.repository.UserRepository;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.OffsetDateTime;

@ApplicationScoped
public class LoginAttemptService {

    @Inject
    UserRepository userRepository;

    @ConfigProperty(name = "login.security.max-failed-attempts", defaultValue = "5")
    int maxFailedAttempts;

    @ConfigProperty(name = "login.security.lockout-minutes", defaultValue = "15")
    int lockoutMinutes;

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public AttemptResult recordFailedAttempt(Long userId) {
        AuthUser user = userRepository.findById(userId);
        if (user == null) {
            return new AttemptResult(0, maxFailedAttempts, false, null);
        }

        int updatedAttempts = user.getFailedAttempts() + 1;
        user.setFailedAttempts(updatedAttempts);

        boolean locked = updatedAttempts >= maxFailedAttempts;
        OffsetDateTime lockedUntil = null;
        if (locked) {
            lockedUntil = OffsetDateTime.now().plusMinutes(lockoutMinutes);
            user.setLockedUntil(lockedUntil);
        }
        userRepository.persist(user);

        int remaining = Math.max(0, maxFailedAttempts - updatedAttempts);
        return new AttemptResult(updatedAttempts, remaining, locked, lockedUntil);
    }

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void resetAttemptsOnSuccess(Long userId) {
        AuthUser user = userRepository.findById(userId);
        if (user == null) {
            return;
        }
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(OffsetDateTime.now());
        userRepository.persist(user);
    }

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void clearExpiredLockout(Long userId) {
        AuthUser user = userRepository.findById(userId);
        if (user == null) {
            return;
        }
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        userRepository.persist(user);
    }

    public int getMaxFailedAttempts() {
        return maxFailedAttempts;
    }

    public int getLockoutMinutes() {
        return lockoutMinutes;
    }

    public record AttemptResult(
            int failedAttempts,
            int remainingAttempts,
            boolean locked,
            OffsetDateTime lockedUntil
    ) {
    }
}
