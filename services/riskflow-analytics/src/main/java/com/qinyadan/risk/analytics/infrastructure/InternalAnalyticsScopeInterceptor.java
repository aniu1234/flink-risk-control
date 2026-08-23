package com.qinyadan.risk.analytics.infrastructure;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

public final class InternalAnalyticsScopeInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (!Boolean.TRUE.equals(
                request.getAttribute(InternalAnalyticsAuthFilter.AUTHENTICATED_ATTRIBUTE))) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "trusted caller is required");
            return false;
        }
        Map<String, String> variables = pathVariables(request);
        if (!matches(request, variables, "X-RiskFlow-Tenant-Id", "tenantId")
                || !matches(request, variables, "X-RiskFlow-Workspace-Id", "workspaceId")
                || !matches(request, variables, "X-RiskFlow-App-Id", "appId")
                || !matches(request, variables, "X-RiskFlow-Environment", "environment")) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "analytics scope not found");
            return false;
        }
        return true;
    }

    private static boolean matches(
            HttpServletRequest request,
            Map<String, String> variables,
            String header,
            String pathVariable) {
        String trustedValue = request.getHeader(header);
        return trustedValue != null
                && !trustedValue.isBlank()
                && Objects.equals(trustedValue, variables.get(pathVariable));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> pathVariables(HttpServletRequest request) {
        Object value = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        return value instanceof Map<?, ?> ? (Map<String, String>) value : Map.of();
    }
}
