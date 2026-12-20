package org.andextech.login.security;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;
import org.andextech.login.shared.exception.BusinessException;

import java.util.Arrays;

@RequiresPermission
@Interceptor
@Priority(Interceptor.Priority.APPLICATION)
public class RequiresPermissionInterceptor {

    @Inject
    AuthContext authContext;

    @AroundInvoke
    public Object checkPermissions(InvocationContext ctx) throws Exception {
        RequiresPermission annotation = ctx.getMethod().getAnnotation(RequiresPermission.class);
        if (annotation == null) {
            annotation = ctx.getTarget().getClass().getAnnotation(RequiresPermission.class);
        }

        if (annotation != null && annotation.value().length > 0) {
            if (!authContext.isAuthenticated()) {
                throw BusinessException.unauthorized("UNAUTHORIZED", "Autorizacion requerida");
            }
            if (!authContext.hasRole("ADMIN_PLATAFORMA") && !authContext.hasAnyPermission(annotation.value())) {
                throw BusinessException.forbidden(
                        "INSUFFICIENT_PERMISSIONS",
                        "No cuenta con los permisos requeridos: " + Arrays.toString(annotation.value())
                );
            }
        }

        return ctx.proceed();
    }
}
