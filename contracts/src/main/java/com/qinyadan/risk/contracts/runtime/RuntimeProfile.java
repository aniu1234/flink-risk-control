package com.qinyadan.risk.contracts.runtime;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Immutable runtime snapshot distributed to online and streaming data planes.
 */
public class RuntimeProfile implements Serializable {
    private static final long serialVersionUID = 1L;

    private String profileId;
    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environment;
    private String releaseId;
    private String version;
    private String status;
    private long createdAt;
    private List<RuleDefinition> rules = new ArrayList<>();

    public RuntimeProfile() {
    }

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }

    public void validate() {
        require(profileId, "profileId");
        require(tenantId, "tenantId");
        require(workspaceId, "workspaceId");
        require(appId, "appId");
        require(environment, "environment");
        require(releaseId, "releaseId");
        require(version, "version");
        if (createdAt <= 0) {
            throw new IllegalArgumentException("createdAt must be positive");
        }
        for (RuleDefinition rule : rules) {
            if (rule == null || isBlank(rule.getRuleId()) || isBlank(rule.getExpression())) {
                throw new IllegalArgumentException("runtime profile contains an invalid rule");
            }
        }
    }

    private static void require(String value, String name) {
        if (isBlank(value)) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public String getProfileId() { return profileId; }
    public void setProfileId(String profileId) { this.profileId = profileId; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public String getWorkspaceId() { return workspaceId; }
    public void setWorkspaceId(String workspaceId) { this.workspaceId = workspaceId; }
    public String getAppId() { return appId; }
    public void setAppId(String appId) { this.appId = appId; }
    public String getEnvironment() { return environment; }
    public void setEnvironment(String environment) { this.environment = environment; }
    public String getReleaseId() { return releaseId; }
    public void setReleaseId(String releaseId) { this.releaseId = releaseId; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
    public List<RuleDefinition> getRules() { return rules; }
    public void setRules(List<RuleDefinition> rules) {
        this.rules = rules == null ? new ArrayList<>() : new ArrayList<>(rules);
    }
}
