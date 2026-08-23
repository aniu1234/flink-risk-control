package com.qinyadan.risk.control.identity.infrastructure;

import com.qinyadan.risk.platform.context.PlatformContextHolder;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

public final class TrustedScopeInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
        if (isPlatformPath(request.getRequestURI())) {
            if (PlatformContextHolder.get() == null) {
                response.sendError(
                        HttpServletResponse.SC_UNAUTHORIZED,
                        "trusted platform identity is required");
                return false;
            }
            return true;
        }
        Map<String, String> variables = pathVariables(request);
        if (!containsScope(variables)) {
            if (isTenantAuthenticatedPath(request.getRequestURI())
                    && TenantContextHolder.get() == null) {
                response.sendError(
                        HttpServletResponse.SC_UNAUTHORIZED, "trusted tenant context is required");
                return false;
            }
            return true;
        }

        TenantContext context = TenantContextHolder.get();
        if (context == null) {
            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED, "trusted tenant context is required");
            return false;
        }
        if (!matches(variables, "tenantId", context.getTenantId())
                || !matches(variables, "workspaceId", context.getWorkspaceId())
                || !matches(variables, "appId", context.getAppId())
                || !matchesEnvironment(variables, context.getEnvironment())) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "resource not found");
            return false;
        }
        return true;
    }

    private static boolean isPlatformPath(String requestUri) {
        return "/api/v1/platform".equals(requestUri)
                || (requestUri != null && requestUri.startsWith("/api/v1/platform/"));
    }

    private static boolean isTenantAuthenticatedPath(String requestUri) {
        return requestUri != null
                && requestUri.startsWith("/api/v1/")
                && !requestUri.startsWith("/api/v1/auth/");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> pathVariables(HttpServletRequest request) {
        Object value = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        return value instanceof Map<?, ?> ? (Map<String, String>) value : Map.of();
    }

    private static boolean containsScope(Map<String, String> variables) {
        return variables.containsKey("tenantId")
                || variables.containsKey("workspaceId")
                || variables.containsKey("appId")
                || variables.containsKey("environmentId")
                || variables.containsKey("environment");
    }

    private static boolean matches(Map<String, String> variables, String key, String trustedValue) {
        return !variables.containsKey(key) || Objects.equals(variables.get(key), trustedValue);
    }

    private static boolean matchesEnvironment(Map<String, String> variables, String trustedValue) {
        return matches(variables, "environmentId", trustedValue)
                && matches(variables, "environment", trustedValue);
    }
}
