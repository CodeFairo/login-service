package org.andextech.login.access.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class AuthUserPermissionOverrideId implements Serializable {

    @Column(name = "access_id", nullable = false)
    private Long accessId;

    @Column(name = "permission_id", nullable = false)
    private Long permissionId;

    public AuthUserPermissionOverrideId() {
    }

    public AuthUserPermissionOverrideId(Long accessId, Long permissionId) {
        this.accessId = accessId;
        this.permissionId = permissionId;
    }

    public Long getAccessId() {
        return accessId;
    }

    public Long getPermissionId() {
        return permissionId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AuthUserPermissionOverrideId that)) return false;
        return Objects.equals(accessId, that.accessId) && Objects.equals(permissionId, that.permissionId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(accessId, permissionId);
    }
}
