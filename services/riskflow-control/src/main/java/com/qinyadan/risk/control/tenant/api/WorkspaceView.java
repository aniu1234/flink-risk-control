package com.qinyadan.risk.control.tenant.api;

import java.time.LocalDateTime;

public class WorkspaceView {
    private final String workspaceId;
    private final String tenantId;
    private final String workspaceCode;
    private final String workspaceName;
    private final String description;
    private final String ownerMemberId;
    private final Integer maxMembers;
    private final Integer maxApps;
    private final Boolean defaultWorkspace;
    private final Boolean isolated;
    private final String status;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public WorkspaceView(
            String workspaceId,
            String tenantId,
            String workspaceCode,
            String workspaceName,
            String description,
            String ownerMemberId,
            Integer maxMembers,
            Integer maxApps,
            Boolean defaultWorkspace,
            Boolean isolated,
            String status,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        this.workspaceId = workspaceId;
        this.tenantId = tenantId;
        this.workspaceCode = workspaceCode;
        this.workspaceName = workspaceName;
        this.description = description;
        this.ownerMemberId = ownerMemberId;
        this.maxMembers = maxMembers;
        this.maxApps = maxApps;
        this.defaultWorkspace = defaultWorkspace;
        this.isolated = isolated;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getWorkspaceCode() {
        return workspaceCode;
    }

    public String getWorkspaceName() {
        return workspaceName;
    }

    public String getDescription() {
        return description;
    }

    public String getOwnerMemberId() {
        return ownerMemberId;
    }

    public Integer getMaxMembers() {
        return maxMembers;
    }

    public Integer getMaxApps() {
        return maxApps;
    }

    public Boolean getDefaultWorkspace() {
        return defaultWorkspace;
    }

    public Boolean getIsolated() {
        return isolated;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
