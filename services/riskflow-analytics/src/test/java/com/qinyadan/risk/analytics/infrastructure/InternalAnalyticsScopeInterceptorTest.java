package com.qinyadan.risk.analytics.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;

class InternalAnalyticsScopeInterceptorTest {
    private final InternalAnalyticsScopeInterceptor interceptor =
            new InternalAnalyticsScopeInterceptor();

    @Test
    void rejectsScopeHeaderThatDoesNotMatchRequestedTenant() throws Exception {
        MockHttpServletRequest request = request();
        request.addHeader("X-RiskFlow-Tenant-Id", "tenant-2");
        addRemainingScopeHeaders(request);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(request, response, new Object()));
        assertEquals(404, response.getStatus());
    }

    @Test
    void acceptsAuthenticatedCallerWithExactScope() throws Exception {
        MockHttpServletRequest request = request();
        request.addHeader("X-RiskFlow-Tenant-Id", "tenant-1");
        addRemainingScopeHeaders(request);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(request, response, new Object()));
    }

    private static MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(InternalAnalyticsAuthFilter.AUTHENTICATED_ATTRIBUTE, Boolean.TRUE);
        request.setAttribute(
                HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
                Map.of(
                        "tenantId", "tenant-1",
                        "workspaceId", "workspace-1",
                        "appId", "app-1",
                        "environment", "prod"));
        return request;
    }

    private static void addRemainingScopeHeaders(MockHttpServletRequest request) {
        request.addHeader("X-RiskFlow-Workspace-Id", "workspace-1");
        request.addHeader("X-RiskFlow-App-Id", "app-1");
        request.addHeader("X-RiskFlow-Environment", "prod");
    }
}
