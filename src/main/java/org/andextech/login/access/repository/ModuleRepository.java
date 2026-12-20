package org.andextech.login.access.repository;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import org.andextech.login.access.model.AuthModule;

import java.util.List;

@ApplicationScoped
public class ModuleRepository implements PanacheRepository<AuthModule> {

    public List<AuthModule> listActiveByApplication(Long applicationId) {
        return list("application.id = ?1 and active = true order by displayOrder asc, code asc", applicationId);
    }
}
