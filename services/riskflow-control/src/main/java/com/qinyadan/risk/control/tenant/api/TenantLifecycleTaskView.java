package com.qinyadan.risk.control.tenant.api;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record TenantLifecycleTaskView(
        String taskId,
        String tenantId,
        String operation,
        String sourceStatus,
        String targetStatus,
        String sourceTaskId,
        String reason,
        String status,
        String currentStepCode,
        String failureReason,
        BigDecimal completionPercent,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<StepView> steps) {
    public record StepView(
            String stepCode,
            String stepName,
            String stepStatus,
            String stepExecutor,
            Integer retryCount,
            String blockingReason,
            LocalDateTime startAt,
            LocalDateTime doneAt) {}
}
