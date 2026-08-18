package com.qinyadan.risk.control.tenant.api;

import java.util.List;

public record TenantOnboardingView(
        String onboardingTaskId,
        String status,
        TenantView tenant,
        WorkspaceView workspace,
        ApplicationView application,
        List<EnvironmentView> environments
) {
}
