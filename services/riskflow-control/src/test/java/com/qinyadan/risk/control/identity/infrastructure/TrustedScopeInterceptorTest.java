package com.qinyadan.risk.control.identity.infrastructure;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.qinyadan.risk.platform.context.PlatformContext;
import com.qinyadan.risk.platform.context.PlatformContextHolder;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.HandlerMapping;

class TrustedScopeInterceptorTest {
    private final TrustedScopeInterceptor interceptor = new TrustedScopeInterceptor();

    @AfterEach
    void clearContext() {
        TenantContextHolder.clear();
        PlatformContextHolder.clear();
    }

    @Test
    void allowsPathThatMatchesTrustedScope() throws Exception {
        TenantContextHolder.set(context());
        HttpServletRequest request =
                request(
                        Map.of(
                                "tenantId",
                                "tenant-1",
                                "workspaceId",
                                "workspace-1",
                                "appId",
                                "app-1",
                                "environmentId",
                                "environment-1"));
        assertTrue(interceptor.preHandle(request, mock(HttpServletResponse.class), new Object()));
    }

    @Test
    void hidesCrossTenantResourceAsNotFound() throws Exception {
        TenantContextHolder.set(context());
        HttpServletResponse response = mock(HttpServletResponse.class);
        assertFalse(
                interceptor.preHandle(
                        request(Map.of("tenantId", "tenant-2")), response, new Object()));
        verify(response).sendError(HttpServletResponse.SC_NOT_FOUND, "resource not found");
    }

    @Test
    void rejectsScopedPathWithoutTrustedContext() throws Exception {
        HttpServletResponse response = mock(HttpServletResponse.class);
        assertFalse(
                interceptor.preHandle(
                        request(Map.of("tenantId", "tenant-1")), response, new Object()));
        verify(response)
                .sendError(
                        HttpServletResponse.SC_UNAUTHORIZED, "trusted tenant context is required");
    }

    @Test
    void delegatesPlatformPathsToPlatformAuthorization() throws Exception {
        HttpServletRequest request = request(Map.of("tenantId", "tenant-2"));
        when(request.getRequestURI()).thenReturn("/api/v1/platform/tenants/tenant-2");
        PlatformContextHolder.set(PlatformContext.fromTrustedClaims("platform-user-1"));

        assertTrue(interceptor.preHandle(request, mock(HttpServletResponse.class), new Object()));
    }

    @Test
    void rejectsPlatformPathWithoutPlatformIdentity() throws Exception {
        HttpServletRequest request = request(Map.of("tenantId", "tenant-2"));
        when(request.getRequestURI()).thenReturn("/api/v1/platform/tenants/tenant-2");
        HttpServletResponse response = mock(HttpServletResponse.class);

        assertFalse(interceptor.preHandle(request, response, new Object()));
        verify(response)
                .sendError(
                        HttpServletResponse.SC_UNAUTHORIZED,
                        "trusted platform identity is required");
    }

    @Test
    void leavesPublicAndPreflightRequestsUntouched() throws Exception {
        HttpServletRequest publicRequest = request(Map.of());
        assertTrue(
                interceptor.preHandle(
                        publicRequest, mock(HttpServletResponse.class), new Object()));
        HttpServletRequest preflight = request(Map.of("tenantId", "tenant-1"));
        when(preflight.getMethod()).thenReturn("OPTIONS");
        assertTrue(interceptor.preHandle(preflight, mock(HttpServletResponse.class), new Object()));
    }

    @Test
    void rejectsUnscopedTenantApiWithoutTrustedIdentity() throws Exception {
        HttpServletRequest request = request(Map.of());
        when(request.getRequestURI()).thenReturn("/api/v1/me/access");
        HttpServletResponse response = mock(HttpServletResponse.class);

        assertFalse(interceptor.preHandle(request, response, new Object()));
        verify(response)
                .sendError(
                        HttpServletResponse.SC_UNAUTHORIZED, "trusted tenant context is required");
    }

    @Test
    void allowsPublicAuthenticationApiWithoutTenantIdentity() throws Exception {
        HttpServletRequest request = request(Map.of());
        when(request.getRequestURI()).thenReturn("/api/v1/auth/sessions");

        assertTrue(interceptor.preHandle(request, mock(HttpServletResponse.class), new Object()));
    }

    private static HttpServletRequest request(Map<String, String> variables) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("GET");
        when(request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE))
                .thenReturn(variables);
        return request;
    }

    private static TenantContext context() {
        return TenantContext.fromTrustedClaims(
                "tenant-1", "workspace-1", "app-1", "environment-1", "user-1");
    }
}
