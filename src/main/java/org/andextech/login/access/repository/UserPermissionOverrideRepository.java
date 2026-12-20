package org.andextech.login.access.repository;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import org.andextech.login.access.model.AuthUserPermissionOverride;
import org.andextech.login.access.model.AuthUserPermissionOverrideId;

import java.util.List;

@ApplicationScoped
public class UserPermissionOverrideRepository implements PanacheRepositoryBase<AuthUserPermissionOverride, AuthUserPermissionOverrideId> {

    public List<AuthUserPermissionOverride> listByAccessId(Long accessId) {
        return list("access.id = ?1", accessId);
    }

    public void deleteByAccessId(Long accessId) {
        delete("access.id = ?1", accessId);
    }
}
