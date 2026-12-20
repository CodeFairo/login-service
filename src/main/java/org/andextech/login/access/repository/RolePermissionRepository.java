package org.andextech.login.access.repository;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import org.andextech.login.access.model.AuthRolePermission;
import org.andextech.login.access.model.AuthRolePermissionId;

import java.util.List;

@ApplicationScoped
public class RolePermissionRepository implements PanacheRepositoryBase<AuthRolePermission, AuthRolePermissionId> {

    public List<AuthRolePermission> listByRoleIds(List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return List.of();
        }
        return list("role.id in ?1 and permission.active = true", roleIds);
    }

    public void deleteByRoleId(Long roleId) {
        delete("role.id = ?1", roleId);
    }
}
