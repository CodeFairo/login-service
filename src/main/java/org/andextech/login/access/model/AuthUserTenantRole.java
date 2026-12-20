package org.andextech.login.access.model;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

@Entity
@Table(name = "auth_user_tenant_role", schema = "auth")
public class AuthUserTenantRole {

    @EmbeddedId
    private AuthUserTenantRoleId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("accessId")
    @JoinColumn(name = "access_id", nullable = false)
    private AuthUserTenantAccess access;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("roleId")
    @JoinColumn(name = "role_id", nullable = false)
    private AuthRole role;

    public AuthUserTenantRole() {
    }

    public AuthUserTenantRole(AuthUserTenantAccess access, AuthRole role) {
        this.access = access;
        this.role = role;
        this.id = new AuthUserTenantRoleId(access.getId(), role.getId());
    }

    public AuthUserTenantRoleId getId() {
        return id;
    }

    public AuthUserTenantAccess getAccess() {
        return access;
    }

    public AuthRole getRole() {
        return role;
    }
}
