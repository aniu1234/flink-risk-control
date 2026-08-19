package com.qinyadan.risk.control.tenant.api;

public class CreateWorkspaceRequest {
    private String workspaceCode;
    private String workspaceName;
    private String description;
    private String ownerMemberId;
    private Integer maxMembers;
    private Integer maxApps;
    private Boolean defaultWorkspace;
    private Boolean isolated;

    public String getWorkspaceCode() {
        return workspaceCode;
    }

    public void setWorkspaceCode(String workspaceCode) {
        this.workspaceCode = workspaceCode;
    }

    public String getWorkspaceName() {
        return workspaceName;
    }

    public void setWorkspaceName(String workspaceName) {
        this.workspaceName = workspaceName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getOwnerMemberId() {
        return ownerMemberId;
    }

    public void setOwnerMemberId(String ownerMemberId) {
        this.ownerMemberId = ownerMemberId;
    }

    public Integer getMaxMembers() {
        return maxMembers;
    }

    public void setMaxMembers(Integer maxMembers) {
        this.maxMembers = maxMembers;
    }

    public Integer getMaxApps() {
        return maxApps;
    }

    public void setMaxApps(Integer maxApps) {
        this.maxApps = maxApps;
    }

    public Boolean getDefaultWorkspace() {
        return defaultWorkspace;
    }

    public void setDefaultWorkspace(Boolean defaultWorkspace) {
        this.defaultWorkspace = defaultWorkspace;
    }

    public Boolean getIsolated() {
        return isolated;
    }

    public void setIsolated(Boolean isolated) {
        this.isolated = isolated;
    }
}
