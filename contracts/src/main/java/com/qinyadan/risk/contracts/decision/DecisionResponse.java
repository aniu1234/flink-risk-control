package com.qinyadan.risk.contracts.decision;

import java.util.List;

public record DecisionResponse(String requestId, String decisionId, String eventId,
                               String tenantId, String workspaceId, String appId,
                               String environment, String subjectId,
                               String runtimeProfileVersion, RiskLevel riskLevel,
                               int riskScore, String action, List<String> matchedRuleIds,
                               boolean degraded, String fallbackReason, String featureVersion,
                               long latencyMs, long decidedAt) {
}
