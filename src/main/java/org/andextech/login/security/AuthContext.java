package org.andextech.login.security;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.json.JsonArray;
import jakarta.json.JsonNumber;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

@RequestScoped
public class AuthContext {

    @Inject
    JsonWebToken jwt;

    public boolean isAuthenticated() {
        return jwt != null && jwt.getRawToken() != null;
    }

    public Long getUserId() {
        return getLongClaim("uid");
    }

    public String getPublicId() {
        return jwt != null ? jwt.getSubject() : null;
    }

    public String getIdentifier() {
        return jwt != null ? jwt.getName() : null;
    }

    public String getAppCode() {
        if (jwt == null) {
            return null;
        }
        String appClaim = jwt.getClaim("app");
        if (appClaim != null && !appClaim.isBlank()) {
            return appClaim;
        }
        Set<String> aud = jwt.getAudience();
        if (aud != null && !aud.isEmpty()) {
            return aud.iterator().next();
        }
        return null;
    }

    public Long getTenantInternalId() {
        return getLongClaim("tid");
    }

    public String getTenantExternalId() {
        return jwt != null ? jwt.getClaim("tenantId") : null;
    }

    public String getTenantCode() {
        return jwt != null ? jwt.getClaim("tenantCode") : null;
    }

    public String getFullName() {
        return jwt != null ? jwt.getClaim("fullName") : null;
    }

    public String getPurpose() {
        return jwt != null ? jwt.getClaim("purpose") : null;
    }

    public Integer getTokenVersion() {
        Long val = getLongClaim("tv");
        return val != null ? val.intValue() : null;
    }

    public Set<String> getRoles() {
        if (jwt == null || jwt.getGroups() == null) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(jwt.getGroups());
    }

    public boolean hasRole(String roleCode) {
        return roleCode != null && getRoles().contains(roleCode);
    }

    public Set<String> getPermissions() {
        if (jwt == null) {
            return Collections.emptySet();
        }
        Object claim = jwt.getClaim("perms");
        if (claim == null) {
            return Collections.emptySet();
        }
        Set<String> result = new LinkedHashSet<>();
        if (claim instanceof JsonArray arr) {
            for (JsonValue item : arr) {
                if (item instanceof JsonString js) {
                    result.add(js.getString());
                } else {
                    result.add(item.toString());
                }
            }
        } else if (claim instanceof Collection<?> col) {
            for (Object item : col) {
                if (item != null) {
                    result.add(item.toString());
                }
            }
        }
        return Collections.unmodifiableSet(result);
    }

    public boolean hasPermission(String permissionCode) {
        return permissionCode != null && getPermissions().contains(permissionCode);
    }

    public boolean hasAnyPermission(String... permissionCodes) {
        if (permissionCodes == null || permissionCodes.length == 0) {
            return true;
        }
        Set<String> perms = getPermissions();
        for (String code : permissionCodes) {
            if (perms.contains(code)) {
                return true;
            }
        }
        return false;
    }

    private Long getLongClaim(String claimName) {
        if (jwt == null) {
            return null;
        }
        Object claim = jwt.getClaim(claimName);
        if (claim instanceof JsonNumber jsonNumber) {
            return jsonNumber.longValue();
        }
        if (claim instanceof Number number) {
            return number.longValue();
        }
        if (claim != null) {
            try {
                return Long.valueOf(claim.toString());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
