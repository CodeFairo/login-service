package org.andextech.login.security;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import org.andextech.login.shared.exception.ErrorResponse;
import org.andextech.login.user.model.UserStatus;
import org.andextech.login.user.repository.UserRepository;

import java.util.Optional;

@Provider
@Priority(Priorities.AUTHENTICATION + 10)
public class TokenVersionFilter implements ContainerRequestFilter {

    @Inject
    AuthContext authContext;

    @Inject
    UserRepository userRepository;

    @Override
    public void filter(ContainerRequestContext requestContext) {
        if (!authContext.isAuthenticated()) {
            return;
        }

        // Un token temporal de cambio de password nunca puede usarse como sesion normal
        String purpose = authContext.getPurpose();
        if (purpose != null && !purpose.isBlank()) {
            abort(requestContext, "INVALID_TOKEN_PURPOSE", "Este token no es valido para acceder a recursos protegidos");
            return;
        }

        Long userId = authContext.getUserId();
        Integer tokenVersion = authContext.getTokenVersion();
        if (userId == null || tokenVersion == null) {
            abort(requestContext, "INVALID_TOKEN", "El token no contiene informacion de sesion valida");
            return;
        }

        Optional<UserRepository.TokenValidationState> stateOpt = userRepository.findTokenValidationState(userId);
        if (stateOpt.isEmpty()) {
            abort(requestContext, "SESSION_INVALIDATED", "La sesion no es valida");
            return;
        }

        UserRepository.TokenValidationState state = stateOpt.get();
        if (state.status() != UserStatus.ACTIVE) {
            abort(requestContext, "USER_INACTIVE", "La cuenta de usuario no se encuentra activa");
            return;
        }

        if (state.tokenVersion() != tokenVersion) {
            abort(requestContext, "SESSION_INVALIDATED", "La sesion ha expirado o fue revocada");
        }
    }

    private void abort(ContainerRequestContext requestContext, String code, String message) {
        requestContext.abortWith(
                Response.status(Response.Status.UNAUTHORIZED)
                        .type(MediaType.APPLICATION_JSON_TYPE)
                        .entity(ErrorResponse.of(code, message))
                        .build()
        );
    }
}
