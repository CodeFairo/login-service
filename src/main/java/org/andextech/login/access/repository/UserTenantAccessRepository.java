package org.andextech.login.access.repository;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import org.andextech.login.access.model.AccessStatus;
import org.andextech.login.access.model.AuthUserTenantAccess;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class UserTenantAccessRepository implements PanacheRepository<AuthUserTenantAccess> {

    public List<AuthUserTenantAccess> listActiveByUserAndApp(Long userId, Long applicationId) {
        return list(
                "user.id = ?1 and application.id = ?2 and status = ?3 order by defaultAccess desc, id asc",
                userId, applicationId, AccessStatus.ACTIVE
        );
    }

    public Optional<AuthUserTenantAccess> findActiveByUserAppAndTenant(Long userId, Long applicationId, Long tenantId) {
        if (tenantId == null) {
            return find(
                    "user.id = ?1 and application.id = ?2 and tenant is null and status = ?3",
                    userId, applicationId, AccessStatus.ACTIVE
            ).firstResultOptional();
        }
        return find(
                "user.id = ?1 and application.id = ?2 and tenant.id = ?3 and status = ?4",
                userId, applicationId, tenantId, AccessStatus.ACTIVE
        ).firstResultOptional();
    }

    public Optional<AuthUserTenantAccess> findAnyByUserAppAndTenant(Long userId, Long applicationId, Long tenantId) {
        if (tenantId == null) {
            return find("user.id = ?1 and application.id = ?2 and tenant is null", userId, applicationId)
                    .firstResultOptional();
        }
        return find("user.id = ?1 and application.id = ?2 and tenant.id = ?3", userId, applicationId, tenantId)
                .firstResultOptional();
    }

    public List<AuthUserTenantAccess> listByTenantId(Long tenantId) {
        return list("tenant.id = ?1 order by createdAt desc", tenantId);
    }
}
