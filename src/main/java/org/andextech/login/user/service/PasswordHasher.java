package org.andextech.login.user.service;

import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class PasswordHasher {

    private static final int BCRYPT_ITERATIONS = 12;

    public String hash(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("Password cannot be blank");
        }
        return BcryptUtil.bcryptHash(rawPassword, BCRYPT_ITERATIONS);
    }

    public boolean matches(String rawPassword, String passwordHash) {
        if (rawPassword == null || passwordHash == null || passwordHash.isBlank()) {
            return false;
        }
        try {
            return BcryptUtil.matches(rawPassword, passwordHash);
        } catch (Exception ex) {
            return false;
        }
    }
}
