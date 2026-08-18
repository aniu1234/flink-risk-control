package com.qinyadan.risk.control.tenant.api;

import java.util.List;

public record CompleteTrialOnboardingRequest(
        String workspaceId,
        String appId,
        String environmentId,
        String adminEmail,
        String adminName,
        String planCode,
        String planVersion,
        String credentialName,
        List<String> credentialScopes
) {
}
