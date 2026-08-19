package com.qinyadan.risk.control.tenant.api;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ProductionOnboardingView(
        String taskId,
        String tenantId,
        String status,
        String ownerUserId,
        String reviewerUserId,
        String currentStepCode,
        String failureReason,
        BigDecimal completionPercent,
        String relatedAppId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<Step> steps
) {
    public record Step(
            String stepCode,
            String stepName,
            String stepStatus,
            String stepExecutor,
            Integer retryCount,
            String blockingReason,
            LocalDateTime startAt,
            LocalDateTime doneAt
    ) {
    }
}
