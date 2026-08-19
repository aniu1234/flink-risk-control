package com.qinyadan.risk.contracts.lifecycle;

public record TenantLifecycleCommand(
        String taskId,
        String tenantId,
        String operation,
        String sourceStatus,
        String targetStatus,
        String sourceTaskId,
        String reason,
        String operatorId,
        String requestId,
        String traceId
) {
}
