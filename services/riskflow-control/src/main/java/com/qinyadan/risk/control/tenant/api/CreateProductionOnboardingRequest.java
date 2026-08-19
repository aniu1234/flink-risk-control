package com.qinyadan.risk.control.tenant.api;

public record CreateProductionOnboardingRequest(
        String workspaceId,
        String appId,
        String environmentId,
        String releaseId,
        String reason
) {
}
