package com.qinyadan.risk.analytics.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class InternalAnalyticsAuthFilterTest {
    @Test
    void rejectsMissingInternalToken() throws Exception {
        InternalAnalyticsAuthFilter filter = new InternalAnalyticsAuthFilter("trusted-token");
        MockHttpServletRequest request =
                new MockHttpServletRequest(
                        "GET",
                        "/internal/v1/analytics/tenants/tenant-1/workspaces/workspace-1/apps/app-1/environments/prod/decision-summary");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (ignoredRequest, ignoredResponse) -> {});

        assertEquals(401, response.getStatus());
    }

    @Test
    void acceptsConfiguredBearerToken() throws Exception {
        InternalAnalyticsAuthFilter filter = new InternalAnalyticsAuthFilter("trusted-token");
        MockHttpServletRequest request =
                new MockHttpServletRequest(
                        "GET",
                        "/internal/v1/analytics/tenants/tenant-1/workspaces/workspace-1/apps/app-1/environments/prod/decision-summary");
        request.addHeader("Authorization", "Bearer trusted-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean invoked = new AtomicBoolean();

        filter.doFilter(request, response, (ignoredRequest, ignoredResponse) -> invoked.set(true));

        assertTrue(invoked.get());
        assertEquals(
                Boolean.TRUE,
                request.getAttribute(InternalAnalyticsAuthFilter.AUTHENTICATED_ATTRIBUTE));
    }
}
