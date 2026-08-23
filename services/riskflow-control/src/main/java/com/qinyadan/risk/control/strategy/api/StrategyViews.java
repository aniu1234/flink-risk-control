package com.qinyadan.risk.control.strategy.api;

import java.time.LocalDateTime;

public final class StrategyViews {
    private StrategyViews() {}

    public record RuleSetView(
            String ruleSetId,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String ruleSetCode,
            String ruleSetName,
            String scenario,
            String purpose,
            String status,
            Long activeVersionNo,
            Long draftVersionNo,
            LocalDateTime createdAt) {}

    public record RuleView(
            String ruleId,
            String ruleSetId,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String ruleCode,
            String ruleName,
            String ruleCategory,
            String ruleType,
            String riskLevel,
            String actionRecommendation,
            Integer priority,
            Integer riskScoreWeight,
            String status,
            Long currentVersionNo,
            Long activeVersionNo,
            LocalDateTime createdAt) {}

    public record RuleVersionView(
            String ruleVersionId,
            String ruleId,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            Long versionNo,
            String dslLanguage,
            String dslText,
            String compiledChecksum,
            String status,
            String approvedBy,
            LocalDateTime approvedAt,
            LocalDateTime createdAt) {}
}
