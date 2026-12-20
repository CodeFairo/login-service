package org.andextech.login.access.repository;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import org.andextech.login.access.model.AuthPermission;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class PermissionRepository implements PanacheRepository<AuthPermission> {

    public List<AuthPermission> listActiveByApplication(Long applicationId) {
        return list("application.id = ?1 and active = true order by module.displayOrder asc, code asc", applicationId);
    }

    public Optional<AuthPermission> findByAppIdAndCode(Long applicationId, String code) {
        if (applicationId == null || code == null || code.isBlank()) {
            return Optional.empty();
        }
        return find("application.id = ?1 and upper(code) = ?2",
                applicationId, code.trim().toUpperCase(Locale.ROOT)).firstResultOptional();
    }

    public List<AuthPermission> findByAppIdAndCodes(Long applicationId, Collection<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return List.of();
        }
        List<String> upperCodes = codes.stream()
                .map(c -> c.trim().toUpperCase(Locale.ROOT))
                .toList();
        return list("application.id = ?1 and active = true and upper(code) in ?2", applicationId, upperCodes);
    }
}
