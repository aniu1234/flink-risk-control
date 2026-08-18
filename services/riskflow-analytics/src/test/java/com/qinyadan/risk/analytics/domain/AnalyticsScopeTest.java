package com.qinyadan.risk.analytics.domain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnalyticsScopeTest {
    @Test void rejectsIncompleteTenantScope() { assertThrows(IllegalArgumentException.class, () -> new AnalyticsScope("tenant", "", "app", "prod")); }
    @Test void acceptsCompleteTenantScope() { assertEquals("tenant", new AnalyticsScope("tenant", "workspace", "app", "prod").tenantId()); }
}
