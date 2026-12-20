package org.andextech.login.shared.exception;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import io.smallrye.jwt.auth.principal.ParseException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

import java.util.LinkedHashMap;
import java.util.Map;

@Provider
public class GlobalExceptionMapper implements ExceptionMapper<Throwable> {

    private static final Logger LOG = Logger.getLogger(GlobalExceptionMapper.class);

    @Override
    public Response toResponse(Throwable ex) {
        if (ex instanceof BusinessException be) {
            return Response.status(be.getHttpStatus())
                    .type(MediaType.APPLICATION_JSON_TYPE)
                    .entity(ErrorResponse.of(be.getCode(), be.getMessage(), be.getDetails()))
                    .build();
        }

        if (ex instanceof ConstraintViolationException cve) {
            Map<String, Object> fields = new LinkedHashMap<>();
            for (ConstraintViolation<?> v : cve.getConstraintViolations()) {
                String path = v.getPropertyPath() != null ? v.getPropertyPath().toString() : "field";
                fields.put(path, v.getMessage());
            }
            return Response.status(Response.Status.BAD_REQUEST)
                    .type(MediaType.APPLICATION_JSON_TYPE)
                    .entity(ErrorResponse.of("VALIDATION_ERROR", "Solicitud invalida", Map.of("fields", fields)))
                    .build();
        }

        if (ex instanceof UnauthorizedException || ex instanceof AuthenticationFailedException || ex instanceof ParseException) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .type(MediaType.APPLICATION_JSON_TYPE)
                    .entity(ErrorResponse.of("UNAUTHORIZED", "Token invalido, expirado o ausente"))
                    .build();
        }

        if (ex instanceof ForbiddenException) {
            return Response.status(Response.Status.FORBIDDEN)
                    .type(MediaType.APPLICATION_JSON_TYPE)
                    .entity(ErrorResponse.of("FORBIDDEN", "No tienes permisos para realizar esta accion"))
                    .build();
        }

        if (ex instanceof WebApplicationException wae) {
            int status = wae.getResponse() != null ? wae.getResponse().getStatus() : 500;
            String code = status == 404 ? "NOT_FOUND" : status == 405 ? "METHOD_NOT_ALLOWED" : "HTTP_" + status;
            String message = wae.getMessage() != null ? wae.getMessage() : "Error procesando la solicitud";
            return Response.status(status)
                    .type(MediaType.APPLICATION_JSON_TYPE)
                    .entity(ErrorResponse.of(code, message))
                    .build();
        }

        LOG.error("Error inesperado no controlado en login-service", ex);
        return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .type(MediaType.APPLICATION_JSON_TYPE)
                .entity(ErrorResponse.of("INTERNAL_ERROR", "Error interno del servidor"))
                .build();
    }
}
