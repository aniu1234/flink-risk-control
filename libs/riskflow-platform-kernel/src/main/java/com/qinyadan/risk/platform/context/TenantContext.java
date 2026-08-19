package com.qinyadan.risk.platform.context;

import java.io.Serializable;
import java.util.Objects;

/**
 * Trusted tenant boundary. It must be created by authentication infrastructure, not request
 * payloads.
 */
public final class TenantContext implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String tenantId;
    private final String workspaceId;
    private final String appId;
    private final String environment;
    private final String subjectId;

    private TenantContext(
            String tenantId,
            String workspaceId,
            String appId,
            String environment,
            String subjectId) {
        this.tenantId = require(tenantId, "tenantId");
        this.workspaceId = require(workspaceId, "workspaceId");
        this.appId = require(appId, "appId");
        this.environment = require(environment, "environment");
        this.subjectId = require(subjectId, "subjectId");
    }

    public static TenantContext fromTrustedClaims(
            String tenantId,
            String workspaceId,
            String appId,
            String environment,
            String subjectId) {
        return new TenantContext(tenantId, workspaceId, appId, environment, subjectId);
    }

    public boolean sameScope(
            String tenantId, String workspaceId, String appId, String environment) {
        return Objects.equals(this.tenantId, tenantId)
                && Objects.equals(this.workspaceId, workspaceId)
                && Objects.equals(this.appId, appId)
                && Objects.equals(this.environment, environment);
    }

    public String scopeKey() {
        return tenantId + ":" + workspaceId + ":" + appId + ":" + environment;
    }

    private static String require(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public String getAppId() {
        return appId;
    }

    public String getEnvironment() {
        return environment;
    }

    public String getSubjectId() {
        return subjectId;
    }
}
