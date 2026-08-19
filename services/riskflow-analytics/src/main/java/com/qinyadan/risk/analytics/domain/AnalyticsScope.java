package com.qinyadan.risk.analytics.domain;

public record AnalyticsScope(
        String tenantId, String workspaceId, String appId, String environment) {
    public AnalyticsScope {
        require(tenantId, "tenantId");
        require(workspaceId, "workspaceId");
        require(appId, "appId");
        require(environment, "environment");
    }

    private static void require(String value, String name) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(name + " must not be blank");
    }
}
