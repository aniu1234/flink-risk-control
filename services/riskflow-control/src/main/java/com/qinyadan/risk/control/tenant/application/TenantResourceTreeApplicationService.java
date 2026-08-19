package com.qinyadan.risk.control.tenant.application;

import com.qinyadan.risk.control.tenant.api.ApplicationView;
import com.qinyadan.risk.control.tenant.api.TenantResourceTreeView;
import com.qinyadan.risk.control.tenant.api.TenantResourceTreeView.ApplicationNode;
import com.qinyadan.risk.control.tenant.api.TenantResourceTreeView.WorkspaceNode;
import com.qinyadan.risk.control.tenant.api.TenantView;
import com.qinyadan.risk.control.tenant.api.WorkspaceView;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TenantResourceTreeApplicationService {
    private final TenantApplicationService tenantApplicationService;
    private final WorkspaceApplicationService workspaceApplicationService;
    private final ApplicationApplicationService applicationApplicationService;
    private final EnvironmentApplicationService environmentApplicationService;

    @Transactional(readOnly = true)
    public TenantResourceTreeView get(String tenantId) {
        TenantView tenant = tenantApplicationService.get(tenantId);
        List<WorkspaceNode> workspaces =
                workspaceApplicationService.list(tenantId).stream()
                        .map(workspace -> workspaceNode(tenantId, workspace))
                        .toList();
        return new TenantResourceTreeView(tenant, workspaces);
    }

    private WorkspaceNode workspaceNode(String tenantId, WorkspaceView workspace) {
        List<ApplicationNode> applications =
                applicationApplicationService.list(tenantId, workspace.getWorkspaceId()).stream()
                        .map(
                                application ->
                                        applicationNode(
                                                tenantId, workspace.getWorkspaceId(), application))
                        .toList();
        return new WorkspaceNode(workspace, applications);
    }

    private ApplicationNode applicationNode(
            String tenantId, String workspaceId, ApplicationView application) {
        return new ApplicationNode(
                application,
                environmentApplicationService.list(tenantId, workspaceId, application.appId()));
    }
}
