package org.andextech.login.access.model;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

@Entity
@Table(name = "auth_user_permission_override", schema = "auth")
public class AuthUserPermissionOverride {

    @EmbeddedId
    private AuthUserPermissionOverrideId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("accessId")
    @JoinColumn(name = "access_id", nullable = false)
    private AuthUserTenantAccess access;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("permissionId")
    @JoinColumn(name = "permission_id", nullable = false)
    private AuthPermission permission;

    @Enumerated(EnumType.STRING)
    @Column(name = "effect", nullable = false, length = 10)
    private OverrideEffect effect;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "granted_by")
    private Long grantedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public AuthUserPermissionOverride() {
    }

    public AuthUserPermissionOverride(AuthUserTenantAccess access, AuthPermission permission, OverrideEffect effect, String reason, Long grantedBy) {
        this.access = access;
        this.permission = permission;
        this.effect = effect;
        this.reason = reason;
        this.grantedBy = grantedBy;
        this.id = new AuthUserPermissionOverrideId(access.getId(), permission.getId());
    }

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = OffsetDateTime.now();
        }
    }

    public AuthUserPermissionOverrideId getId() {
        return id;
    }

    public AuthUserTenantAccess getAccess() {
        return access;
    }

    public AuthPermission getPermission() {
        return permission;
    }

    public OverrideEffect getEffect() {
        return effect;
    }

    public void setEffect(OverrideEffect effect) {
        this.effect = effect;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Long getGrantedBy() {
        return grantedBy;
    }

    public void setGrantedBy(Long grantedBy) {
        this.grantedBy = grantedBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
