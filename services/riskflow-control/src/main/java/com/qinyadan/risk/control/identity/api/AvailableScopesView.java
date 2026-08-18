package com.qinyadan.risk.control.identity.api;

import java.util.List;

public record AvailableScopesView(
        String userId,
        ScopeSelection currentScope,
        List<TenantScope> tenants
) {
    public record ScopeSelection(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId
    ) {
    }

    public record TenantScope(
            String tenantId,
            String tenantCode,
            String tenantName,
            String status,
            String memberId,
            List<WorkspaceScope> workspaces
    ) {
    }

    public record WorkspaceScope(
            String workspaceId,
            String workspaceCode,
            String workspaceName,
            boolean defaultWorkspace,
            List<ApplicationScope> applications
    ) {
    }

    public record ApplicationScope(
            String appId,
            String appCode,
            String appName,
            String status,
            List<EnvironmentScope> environments
    ) {
    }

    public record EnvironmentScope(
            String environmentId,
            String environment,
            String status,
            boolean current
    ) {
    }
}
