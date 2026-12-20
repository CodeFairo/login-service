package org.andextech.login.access.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class AuthUserTenantRoleId implements Serializable {

    @Column(name = "access_id", nullable = false)
    private Long accessId;

    @Column(name = "role_id", nullable = false)
    private Long roleId;

    public AuthUserTenantRoleId() {
    }

    public AuthUserTenantRoleId(Long accessId, Long roleId) {
        this.accessId = accessId;
        this.roleId = roleId;
    }

    public Long getAccessId() {
        return accessId;
    }

    public Long getRoleId() {
        return roleId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AuthUserTenantRoleId that)) return false;
        return Objects.equals(accessId, that.accessId) && Objects.equals(roleId, that.roleId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(accessId, roleId);
    }
}
