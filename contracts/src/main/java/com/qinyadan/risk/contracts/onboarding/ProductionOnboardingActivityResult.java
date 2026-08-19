package com.qinyadan.risk.contracts.onboarding;

public record ProductionOnboardingActivityResult(
        String taskId,
        String stepCode,
        String status,
        String resourceId,
        String detail
) {
}
