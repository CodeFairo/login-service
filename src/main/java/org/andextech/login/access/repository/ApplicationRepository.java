package org.andextech.login.access.repository;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import org.andextech.login.access.model.AuthApplication;

import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class ApplicationRepository implements PanacheRepository<AuthApplication> {

    public Optional<AuthApplication> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return find("upper(code) = ?1", code.trim().toUpperCase(Locale.ROOT)).firstResultOptional();
    }
}
