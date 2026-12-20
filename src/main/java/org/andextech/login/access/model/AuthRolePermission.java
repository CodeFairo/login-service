package org.andextech.login.access.model;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

@Entity
@Table(name = "auth_role_permission", schema = "auth")
public class AuthRolePermission {

    @EmbeddedId
    private AuthRolePermissionId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("roleId")
    @JoinColumn(name = "role_id", nullable = false)
    private AuthRole role;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("permissionId")
    @JoinColumn(name = "permission_id", nullable = false)
    private AuthPermission permission;

    public AuthRolePermission() {
    }

    public AuthRolePermission(AuthRole role, AuthPermission permission) {
        this.role = role;
        this.permission = permission;
        this.id = new AuthRolePermissionId(role.getId(), permission.getId());
    }

    public AuthRolePermissionId getId() {
        return id;
    }

    public AuthRole getRole() {
        return role;
    }

    public AuthPermission getPermission() {
        return permission;
    }
}
