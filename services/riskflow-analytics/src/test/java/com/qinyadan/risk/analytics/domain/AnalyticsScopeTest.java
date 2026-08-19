package com.qinyadan.risk.analytics.domain;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AnalyticsScopeTest {
    @Test
    void rejectsIncompleteTenantScope() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new AnalyticsScope("tenant", "", "app", "prod"));
    }

    @Test
    void acceptsCompleteTenantScope() {
        assertEquals("tenant", new AnalyticsScope("tenant", "workspace", "app", "prod").tenantId());
    }
}
