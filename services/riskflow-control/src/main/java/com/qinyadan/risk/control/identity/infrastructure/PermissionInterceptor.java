package com.qinyadan.risk.control.identity.infrastructure;

import com.qinyadan.risk.control.identity.api.RequirePermission;
import com.qinyadan.risk.control.identity.application.PermissionAuthorizer;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

public class PermissionInterceptor implements HandlerInterceptor {
    private final PermissionAuthorizer permissionAuthorizer;

    public PermissionInterceptor(PermissionAuthorizer permissionAuthorizer) {
        this.permissionAuthorizer = permissionAuthorizer;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (!(handler instanceof HandlerMethod method)) return true;
        RequirePermission required = method.getMethodAnnotation(RequirePermission.class);
        if (required == null)
            required = method.getBeanType().getAnnotation(RequirePermission.class);
        if (required == null) return true;

        TenantContext context = TenantContextHolder.get();
        if (context == null) {
            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED, "trusted tenant context is required");
            return false;
        }
        if (!permissionAuthorizer.isAllowed(context, required.value())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "permission denied");
            return false;
        }
        return true;
    }
}
