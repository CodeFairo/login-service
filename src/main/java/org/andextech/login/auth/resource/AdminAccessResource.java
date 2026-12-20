package org.andextech.login.auth.resource;

import io.quarkus.security.Authenticated;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.andextech.login.access.service.AccessManagementService;
import org.andextech.login.auth.dto.ApplicationCatalogResponse;
import org.andextech.login.auth.dto.BootstrapAdminRequest;
import org.andextech.login.auth.dto.CreateRoleRequest;
import org.andextech.login.auth.dto.CreateTenantRequest;
import org.andextech.login.auth.dto.CreateUserAccessRequest;
import org.andextech.login.auth.dto.GrantTenantAccessRequest;
import org.andextech.login.auth.dto.ResetTempPasswordRequest;
import org.andextech.login.auth.dto.TenantResponse;
import org.andextech.login.auth.dto.UpdatePermissionOverridesRequest;
import org.andextech.login.auth.dto.UpdateRoleRequest;
import org.andextech.login.auth.dto.UpdateUserRolesRequest;
import org.andextech.login.auth.dto.UpdateUserStatusRequest;
import org.andextech.login.auth.dto.UserTenantSummaryResponse;
import org.andextech.login.security.RequiresPermission;

import java.util.List;

@Path("/v1/admin")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AdminAccessResource {

    @Inject
    AccessManagementService accessManagementService;

    @POST
    @Path("/bootstrap")
    @PermitAll
    public Response bootstrap(
            @Valid BootstrapAdminRequest request,
            @HeaderParam("X-Bootstrap-Secret") String bootstrapSecret
    ) {
        UserTenantSummaryResponse created = accessManagementService.bootstrapPlatformAdmin(request, bootstrapSecret);
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @GET
    @Path("/applications/{appCode}/catalog")
    @Authenticated
    @RequiresPermission({"USUARIO_NEGOCIO:READ", "ROL_NEGOCIO:MANAGE"})
    public ApplicationCatalogResponse getCatalog(
            @PathParam("appCode") String appCode,
            @QueryParam("tenantCode") String tenantCode
    ) {
        return accessManagementService.getApplicationCatalog(appCode, tenantCode);
    }

    @POST
    @Path("/tenants")
    @RolesAllowed({"ADMIN_PLATAFORMA"})
    public Response createTenant(@Valid CreateTenantRequest request) {
        TenantResponse created = accessManagementService.createTenant(request);
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @GET
    @Path("/applications/{appCode}/tenants")
    @Authenticated
    @RequiresPermission({"USUARIO_NEGOCIO:READ"})
    public List<TenantResponse> listTenants(@PathParam("appCode") String appCode) {
        return accessManagementService.listTenants(appCode);
    }

    @POST
    @Path("/users")
    @Authenticated
    @RequiresPermission({"USUARIO_NEGOCIO:MANAGE"})
    public Response createUser(@Valid CreateUserAccessRequest request) {
        UserTenantSummaryResponse created = accessManagementService.createUserWithAccess(request);
        return Response.status(Response.Status.CREATED).entity(created).build();
    }

    @POST
    @Path("/users/{userId}/tenant-access")
    @Authenticated
    @RequiresPermission({"USUARIO_NEGOCIO:MANAGE"})
    public Response grantTenantAccess(
            @PathParam("userId") Long userId,
            @Valid GrantTenantAccessRequest request
    ) {
        UserTenantSummaryResponse summary = accessManagementService.grantTenantAccess(userId, request);
        return Response.status(Response.Status.CREATED).entity(summary).build();
    }

    @GET
    @Path("/tenants/{tenantId}/users")
    @Authenticated
    @RequiresPermission({"USUARIO_NEGOCIO:READ"})
    public List<UserTenantSummaryResponse> listTenantUsers(@PathParam("tenantId") Long tenantId) {
        return accessManagementService.listTenantUsers(tenantId);
    }

    @PUT
    @Path("/tenants/{tenantId}/users/{userId}/roles")
    @Authenticated
    @RequiresPermission({"USUARIO_NEGOCIO:MANAGE"})
    public UserTenantSummaryResponse updateUserRoles(
            @PathParam("tenantId") Long tenantId,
            @PathParam("userId") Long userId,
            @Valid UpdateUserRolesRequest request
    ) {
        return accessManagementService.updateUserRolesInTenant(tenantId, userId, request);
    }

    @PATCH
    @Path("/tenants/{tenantId}/users/{userId}/status")
    @Authenticated
    @RequiresPermission({"USUARIO_NEGOCIO:MANAGE"})
    public UserTenantSummaryResponse updateUserStatus(
            @PathParam("tenantId") Long tenantId,
            @PathParam("userId") Long userId,
            @Valid UpdateUserStatusRequest request
    ) {
        return accessManagementService.updateUserStatusInTenant(tenantId, userId, request);
    }

    @PUT
    @Path("/tenants/{tenantId}/users/{userId}/overrides")
    @Authenticated
    @RequiresPermission({"USUARIO_NEGOCIO:MANAGE"})
    public UserTenantSummaryResponse updatePermissionOverrides(
            @PathParam("tenantId") Long tenantId,
            @PathParam("userId") Long userId,
            @Valid UpdatePermissionOverridesRequest request
    ) {
        return accessManagementService.updatePermissionOverrides(tenantId, userId, request);
    }

    @POST
    @Path("/users/{userId}/reset-temporary-password")
    @Authenticated
    @RequiresPermission({"USUARIO_NEGOCIO:MANAGE"})
    public Response resetTemporaryPassword(
            @PathParam("userId") Long userId,
            @Valid ResetTempPasswordRequest request
    ) {
        accessManagementService.resetTemporaryPassword(userId, request);
        return Response.noContent().build();
    }

    @POST
    @Path("/users/{userId}/unlock")
    @Consumes(MediaType.WILDCARD)
    @Authenticated
    @RequiresPermission({"USUARIO_NEGOCIO:MANAGE"})
    public Response unlockUser(@PathParam("userId") Long userId) {
        accessManagementService.unlockUser(userId);
        return Response.noContent().build();
    }

    @POST
    @Path("/roles")
    @Authenticated
    @RequiresPermission({"ROL_NEGOCIO:MANAGE"})
    public Response createRole(@Valid CreateRoleRequest request) {
        ApplicationCatalogResponse.RoleDto role = accessManagementService.createCustomRole(request);
        return Response.status(Response.Status.CREATED).entity(role).build();
    }

    @PUT
    @Path("/roles/{roleId}")
    @Authenticated
    @RequiresPermission({"ROL_NEGOCIO:MANAGE"})
    public ApplicationCatalogResponse.RoleDto updateRole(
            @PathParam("roleId") Long roleId,
            @Valid UpdateRoleRequest request
    ) {
        return accessManagementService.updateCustomRole(roleId, request);
    }
}
