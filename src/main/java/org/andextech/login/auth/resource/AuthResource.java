package org.andextech.login.auth.resource;

import io.quarkus.security.Authenticated;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.PermitAll;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.andextech.login.auth.dto.ChangePasswordRequest;
import org.andextech.login.auth.dto.ChangeTemporaryPasswordRequest;
import org.andextech.login.auth.dto.LoginRequest;
import org.andextech.login.auth.dto.LoginResponse;
import org.andextech.login.auth.dto.LogoutRequest;
import org.andextech.login.auth.dto.RefreshTokenRequest;
import org.andextech.login.auth.dto.SwitchTenantRequest;
import org.andextech.login.auth.service.AuthenticationService;
import org.andextech.login.token.service.JwksService;

import java.util.Map;

@Path("/v1/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    AuthenticationService authenticationService;

    @Inject
    JwksService jwksService;

    @POST
    @Path("/login")
    @PermitAll
    public LoginResponse login(
            @Valid LoginRequest request,
            @Context HttpServerRequest httpRequest,
            @HeaderParam("X-Forwarded-For") String forwardedFor,
            @HeaderParam("User-Agent") String userAgent
    ) {
        return authenticationService.login(request, resolveClientIp(forwardedFor, httpRequest), userAgent);
    }

    @POST
    @Path("/change-temporary-password")
    @PermitAll
    public Response changeTemporaryPassword(
            @Valid ChangeTemporaryPasswordRequest request,
            @Context HttpServerRequest httpRequest,
            @HeaderParam("X-Forwarded-For") String forwardedFor
    ) {
        authenticationService.changeTemporaryPassword(request, resolveClientIp(forwardedFor, httpRequest));
        return Response.noContent().build();
    }

    @POST
    @Path("/refresh")
    @PermitAll
    public LoginResponse refresh(
            @Valid RefreshTokenRequest request,
            @Context HttpServerRequest httpRequest,
            @HeaderParam("X-Forwarded-For") String forwardedFor,
            @HeaderParam("User-Agent") String userAgent
    ) {
        return authenticationService.refresh(request, resolveClientIp(forwardedFor, httpRequest), userAgent);
    }

    @POST
    @Path("/switch-tenant")
    @Authenticated
    public LoginResponse switchTenant(
            @Valid SwitchTenantRequest request,
            @Context HttpServerRequest httpRequest,
            @HeaderParam("X-Forwarded-For") String forwardedFor,
            @HeaderParam("User-Agent") String userAgent
    ) {
        return authenticationService.switchTenant(request, resolveClientIp(forwardedFor, httpRequest), userAgent);
    }

    @POST
    @Path("/change-password")
    @Authenticated
    public Response changePassword(
            @Valid ChangePasswordRequest request,
            @Context HttpServerRequest httpRequest,
            @HeaderParam("X-Forwarded-For") String forwardedFor
    ) {
        authenticationService.changePassword(request, resolveClientIp(forwardedFor, httpRequest));
        return Response.noContent().build();
    }

    @POST
    @Path("/logout")
    @PermitAll
    public Response logout(
            LogoutRequest request,
            @Context HttpServerRequest httpRequest,
            @HeaderParam("X-Forwarded-For") String forwardedFor
    ) {
        String token = request != null ? request.refreshToken() : null;
        authenticationService.logout(token, resolveClientIp(forwardedFor, httpRequest));
        return Response.noContent().build();
    }

    @POST
    @Path("/logout-all")
    @Consumes(MediaType.WILDCARD)
    @Authenticated
    public Response logoutAll(
            @Context HttpServerRequest httpRequest,
            @HeaderParam("X-Forwarded-For") String forwardedFor
    ) {
        authenticationService.logoutAll(resolveClientIp(forwardedFor, httpRequest));
        return Response.noContent().build();
    }

    @GET
    @Path("/me")
    @Authenticated
    public LoginResponse me() {
        return authenticationService.getCurrentSessionProfile();
    }

    @GET
    @Path("/.well-known/jwks.json")
    @PermitAll
    public Map<String, Object> jwks() {
        return jwksService.getJwks();
    }

    private String resolveClientIp(String forwardedFor, HttpServerRequest request) {
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        if (request != null && request.remoteAddress() != null) {
            return request.remoteAddress().hostAddress();
        }
        return "unknown";
    }
}
