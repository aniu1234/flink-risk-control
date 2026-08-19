package com.qinyadan.risk.control.riskops.api;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class RiskOperationRequests {
    private RiskOperationRequests() {}

    public record CreateCase(
            String caseType,
            String priority,
            String assignedTo,
            String ownerTeam,
            LocalDateTime dueAt,
            String reason) {}

    public record TransitionCase(
            String toStatus,
            String reason,
            String assignedTo,
            String finalDecision,
            LocalDateTime nextDueAt,
            String evidenceJson) {}

    public record CreateFeedback(
            String feedbackType,
            String label,
            BigDecimal confidence,
            String labelSource,
            String evidenceJson) {}

    public record CreateDisposition(
            String idempotencyId,
            String sourceSystem,
            String executedAction,
            String executionStatus,
            String businessResult,
            BigDecimal resultAmount,
            String businessOrderId,
            String merchantReference,
            LocalDateTime executedAt,
            String evidenceJson,
            BigDecimal confidence) {}

    public record AddTag(String tagName) {}
}
