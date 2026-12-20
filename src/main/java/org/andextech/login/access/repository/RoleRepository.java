package org.andextech.login.access.repository;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import org.andextech.login.access.model.AuthRole;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class RoleRepository implements PanacheRepository<AuthRole> {

    public List<AuthRole> listAvailableForApplication(Long applicationId, Long tenantId) {
        if (tenantId == null) {
            return list("application.id = ?1 and tenant is null and active = true order by code asc", applicationId);
        }
        return list("application.id = ?1 and (tenant is null or tenant.id = ?2) and active = true order by code asc",
                applicationId, tenantId);
    }

    public Optional<AuthRole> findAvailableRoleByCode(Long applicationId, Long tenantId, String roleCode) {
        if (applicationId == null || roleCode == null || roleCode.isBlank()) {
            return Optional.empty();
        }
        String normalized = roleCode.trim().toUpperCase(Locale.ROOT);
        if (tenantId != null) {
            Optional<AuthRole> tenantRole = find(
                    "application.id = ?1 and tenant.id = ?2 and upper(code) = ?3 and active = true",
                    applicationId, tenantId, normalized
            ).firstResultOptional();
            if (tenantRole.isPresent()) {
                return tenantRole;
            }
        }
        return find(
                "application.id = ?1 and tenant is null and upper(code) = ?2 and active = true",
                applicationId, normalized
        ).firstResultOptional();
    }

    public boolean existsTenantRoleCode(Long applicationId, Long tenantId, String roleCode) {
        String normalized = roleCode.trim().toUpperCase(Locale.ROOT);
        if (tenantId == null) {
            return count("application.id = ?1 and tenant is null and upper(code) = ?2", applicationId, normalized) > 0;
        }
        return count("application.id = ?1 and (tenant is null or tenant.id = ?2) and upper(code) = ?3",
                applicationId, tenantId, normalized) > 0;
    }
}
