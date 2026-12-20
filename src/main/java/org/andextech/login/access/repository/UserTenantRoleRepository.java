package org.andextech.login.access.repository;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import org.andextech.login.access.model.AuthUserTenantRole;
import org.andextech.login.access.model.AuthUserTenantRoleId;

import java.util.List;

@ApplicationScoped
public class UserTenantRoleRepository implements PanacheRepositoryBase<AuthUserTenantRole, AuthUserTenantRoleId> {

    public List<AuthUserTenantRole> listByAccessId(Long accessId) {
        return list("access.id = ?1", accessId);
    }

    public List<AuthUserTenantRole> listByRoleId(Long roleId) {
        return list("role.id = ?1", roleId);
    }

    public void deleteByAccessId(Long accessId) {
        delete("access.id = ?1", accessId);
    }
}
