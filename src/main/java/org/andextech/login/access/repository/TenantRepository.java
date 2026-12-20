package org.andextech.login.access.repository;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import org.andextech.login.access.model.AuthTenant;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class TenantRepository implements PanacheRepository<AuthTenant> {

    public Optional<AuthTenant> findByAppIdAndCode(Long applicationId, String tenantCode) {
        if (applicationId == null || tenantCode == null || tenantCode.isBlank()) {
            return Optional.empty();
        }
        return find("application.id = ?1 and upper(code) = ?2",
                applicationId, tenantCode.trim().toUpperCase(Locale.ROOT))
                .firstResultOptional();
    }

    public List<AuthTenant> listByApplicationId(Long applicationId) {
        return list("application.id = ?1 order by name asc", applicationId);
    }
}
