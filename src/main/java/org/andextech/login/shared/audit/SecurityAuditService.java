package org.andextech.login.shared.audit;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class SecurityAuditService {

    @Inject
    EntityManager entityManager;

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void record(
            String eventType,
            Long userId,
            String applicationCode,
            Long tenantId,
            String identifier,
            String ipAddress,
            String details
    ) {
        AuthAuditLog entry = new AuthAuditLog();
        entry.setEventType(eventType);
        entry.setUserId(userId);
        entry.setApplicationCode(applicationCode);
        entry.setTenantId(tenantId);
        entry.setIdentifier(truncate(identifier, 255));
        entry.setIpAddress(truncate(ipAddress, 64));
        entry.setDetails(truncate(details, 500));
        entityManager.persist(entry);
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
