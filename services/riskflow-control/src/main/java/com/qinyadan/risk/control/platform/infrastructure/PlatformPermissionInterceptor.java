package com.qinyadan.risk.control.platform.infrastructure;

import com.qinyadan.risk.control.platform.api.RequirePlatformPermission;
import com.qinyadan.risk.control.platform.application.PlatformPermissionAuthorizer;
import com.qinyadan.risk.platform.context.PlatformContext;
import com.qinyadan.risk.platform.context.PlatformContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

public class PlatformPermissionInterceptor implements HandlerInterceptor {
    private final PlatformPermissionAuthorizer authorizer;

    public PlatformPermissionInterceptor(PlatformPermissionAuthorizer authorizer) {
        this.authorizer = authorizer;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (!(handler instanceof HandlerMethod method)) return true;
        RequirePlatformPermission required =
                method.getMethodAnnotation(RequirePlatformPermission.class);
        if (required == null)
            required = method.getBeanType().getAnnotation(RequirePlatformPermission.class);
        if (required == null) return true;
        PlatformContext context = PlatformContextHolder.get();
        if (context == null) {
            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED, "trusted platform identity is required");
            return false;
        }
        if (!authorizer.isAllowed(context, required.value())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "platform permission denied");
            return false;
        }
        return true;
    }
}
