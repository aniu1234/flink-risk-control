package com.qinyadan.risk.control.riskops.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class RiskOperationModels {
    private RiskOperationModels() {}

    public record Scope(String tenantId, String workspaceId, String appId, String environmentId) {}

    public record Decision(
            String decisionId,
            String requestId,
            String eventId,
            String subjectType,
            String subjectIdHash,
            String decisionMode,
            String riskLevel,
            BigDecimal riskScore,
            String finalAction,
            String decisionStatus,
            String reasonCodesJson,
            String explanationJson,
            Long snapshotVersion,
            Integer latencyMs,
            boolean fallback,
            String fallbackReason,
            LocalDateTime decidedAt) {}

    public record RuleHit(
            String hitId,
            String ruleId,
            String ruleVersionId,
            String ruleCode,
            boolean hit,
            BigDecimal calcScore,
            Integer scoreWeight,
            String action,
            String matchedReasonCode,
            String reasonDetailJson,
            String featureSnapshotJson,
            Integer evaluationLatencyMs) {}

    public record Disposition(
            String dispositionId,
            String executedAction,
            String executionStatus,
            String businessResult,
            BigDecimal resultAmount,
            String businessOrderId,
            String merchantReference,
            LocalDateTime executedAt,
            String evidenceJson,
            BigDecimal confidence,
            boolean effective) {}

    public record Feedback(
            String feedbackId,
            String decisionId,
            String caseId,
            String feedbackType,
            String label,
            BigDecimal confidence,
            String labelerUserId,
            String labelSource,
            LocalDateTime labeledAt,
            boolean effective,
            String evidenceJson) {}

    public record Tag(
            String tagId,
            String targetType,
            String targetId,
            String tagName,
            String operatorUserId,
            LocalDateTime createdAt) {}

    public record RiskCase(
            String caseId,
            String caseNo,
            String caseType,
            String subjectType,
            String subjectIdHash,
            String status,
            String priority,
            String assignedTo,
            String ownerTeam,
            LocalDateTime dueAt,
            LocalDateTime closedAt,
            boolean slaBreach,
            int decisionCount,
            int hitRuleCount,
            String finalDecision,
            String closingReason,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            Long rowVersion) {}

    public record CaseTransition(
            String transitionId,
            String fromStatus,
            String toStatus,
            String reason,
            String operatorUserId,
            LocalDateTime occurredAt,
            LocalDateTime nextDueAt,
            String evidenceJson) {}

    public record DecisionPage(List<Decision> items, long total, int page, int pageSize) {}

    public record CasePage(List<RiskCase> items, long total, int page, int pageSize) {}
}
