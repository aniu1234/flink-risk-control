package com.qinyadan.risk.control.tenant.api;

import java.time.LocalDateTime;

public record EnvironmentView(
        String environmentId,
        String tenantId,
        String appId,
        String workspaceId,
        String environment,
        String decisionMode,
        String failPolicy,
        String staticFailAction,
        Integer decisionTimeoutMs,
        Integer maxQps,
        Integer maxBurst,
        String status,
        String routingNamespace,
        String resourceRouteId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
