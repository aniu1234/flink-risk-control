package com.qinyadan.risk.control.tenant.api;

import java.util.List;

public record TenantResourceTreeView(TenantView tenant, List<WorkspaceNode> workspaces) {
    public record WorkspaceNode(WorkspaceView workspace, List<ApplicationNode> applications) {}

    public record ApplicationNode(
            ApplicationView application, List<EnvironmentView> environments) {}
}
