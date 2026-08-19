package com.qinyadan.risk.contracts.onboarding;

public record ProductionOnboardingCommand(
        String taskId,
        String tenantId,
        String workspaceId,
        String appId,
        String environmentId,
        String releaseId,
        String operatorId,
        String requestId,
        String traceId
) {
}
