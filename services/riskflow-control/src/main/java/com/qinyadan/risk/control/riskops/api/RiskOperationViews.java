package com.qinyadan.risk.control.riskops.api;

import com.qinyadan.risk.control.riskops.domain.RiskOperationModels;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class RiskOperationViews {
    private RiskOperationViews() {}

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
            LocalDateTime decidedAt) {
        public static Decision from(RiskOperationModels.Decision value) {
            return new Decision(
                    value.decisionId(),
                    value.requestId(),
                    value.eventId(),
                    value.subjectType(),
                    value.subjectIdHash(),
                    value.decisionMode(),
                    value.riskLevel(),
                    value.riskScore(),
                    value.finalAction(),
                    value.decisionStatus(),
                    value.reasonCodesJson(),
                    value.explanationJson(),
                    value.snapshotVersion(),
                    value.latencyMs(),
                    value.fallback(),
                    value.fallbackReason(),
                    value.decidedAt());
        }
    }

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
            Integer evaluationLatencyMs) {
        public static RuleHit from(RiskOperationModels.RuleHit value) {
            return new RuleHit(
                    value.hitId(),
                    value.ruleId(),
                    value.ruleVersionId(),
                    value.ruleCode(),
                    value.hit(),
                    value.calcScore(),
                    value.scoreWeight(),
                    value.action(),
                    value.matchedReasonCode(),
                    value.reasonDetailJson(),
                    value.featureSnapshotJson(),
                    value.evaluationLatencyMs());
        }
    }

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
            boolean effective) {
        public static Disposition from(RiskOperationModels.Disposition value) {
            return new Disposition(
                    value.dispositionId(),
                    value.executedAction(),
                    value.executionStatus(),
                    value.businessResult(),
                    value.resultAmount(),
                    value.businessOrderId(),
                    value.merchantReference(),
                    value.executedAt(),
                    value.evidenceJson(),
                    value.confidence(),
                    value.effective());
        }
    }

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
            String evidenceJson) {
        public static Feedback from(RiskOperationModels.Feedback value) {
            return new Feedback(
                    value.feedbackId(),
                    value.decisionId(),
                    value.caseId(),
                    value.feedbackType(),
                    value.label(),
                    value.confidence(),
                    value.labelerUserId(),
                    value.labelSource(),
                    value.labeledAt(),
                    value.effective(),
                    value.evidenceJson());
        }
    }

    public record Tag(
            String tagId,
            String targetType,
            String targetId,
            String tagName,
            String operatorUserId,
            LocalDateTime createdAt) {
        public static Tag from(RiskOperationModels.Tag value) {
            return new Tag(
                    value.tagId(),
                    value.targetType(),
                    value.targetId(),
                    value.tagName(),
                    value.operatorUserId(),
                    value.createdAt());
        }
    }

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
            Long rowVersion) {
        public static RiskCase from(RiskOperationModels.RiskCase value) {
            return new RiskCase(
                    value.caseId(),
                    value.caseNo(),
                    value.caseType(),
                    value.subjectType(),
                    value.subjectIdHash(),
                    value.status(),
                    value.priority(),
                    value.assignedTo(),
                    value.ownerTeam(),
                    value.dueAt(),
                    value.closedAt(),
                    value.slaBreach(),
                    value.decisionCount(),
                    value.hitRuleCount(),
                    value.finalDecision(),
                    value.closingReason(),
                    value.createdAt(),
                    value.updatedAt(),
                    value.rowVersion());
        }
    }

    public record CaseTransition(
            String transitionId,
            String fromStatus,
            String toStatus,
            String reason,
            String operatorUserId,
            LocalDateTime occurredAt,
            LocalDateTime nextDueAt,
            String evidenceJson) {
        public static CaseTransition from(RiskOperationModels.CaseTransition value) {
            return new CaseTransition(
                    value.transitionId(),
                    value.fromStatus(),
                    value.toStatus(),
                    value.reason(),
                    value.operatorUserId(),
                    value.occurredAt(),
                    value.nextDueAt(),
                    value.evidenceJson());
        }
    }

    public record DecisionPage(List<Decision> items, long total, int page, int pageSize) {}

    public record DecisionDetail(
            Decision decision,
            List<RuleHit> ruleHits,
            List<Disposition> dispositions,
            List<Feedback> feedback,
            List<Tag> tags,
            List<RiskCase> cases) {}

    public record CasePage(List<RiskCase> items, long total, int page, int pageSize) {}

    public record CaseDetail(
            RiskCase riskCase,
            List<String> decisionIds,
            List<CaseTransition> transitions,
            List<Feedback> feedback,
            List<Tag> tags) {}
}
