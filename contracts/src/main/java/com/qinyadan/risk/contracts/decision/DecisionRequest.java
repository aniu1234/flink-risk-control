package com.qinyadan.risk.contracts.decision;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/** Canonical synchronous decision request. Tenant fields are populated by a trusted boundary. */
public class DecisionRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private String requestId;
    private String decisionId;
    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environment;
    private String subjectId;
    private String eventType;
    private String runtimeProfileVersion;
    private long occurredAt;
    private Map<String, Object> features = new LinkedHashMap<>();
    private Map<String, Object> attributes = new LinkedHashMap<>();

    public DecisionRequest() {}

    public void validate() {
        require(requestId, "requestId");
        require(decisionId, "decisionId");
        require(tenantId, "tenantId");
        require(workspaceId, "workspaceId");
        require(appId, "appId");
        require(environment, "environment");
        require(subjectId, "subjectId");
        require(eventType, "eventType");
        require(runtimeProfileVersion, "runtimeProfileVersion");
        if (occurredAt <= 0) {
            throw new IllegalArgumentException("occurredAt must be positive");
        }
    }

    private static void require(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getDecisionId() {
        return decisionId;
    }

    public void setDecisionId(String decisionId) {
        this.decisionId = decisionId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getEnvironment() {
        return environment;
    }

    public void setEnvironment(String environment) {
        this.environment = environment;
    }

    public String getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(String subjectId) {
        this.subjectId = subjectId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getRuntimeProfileVersion() {
        return runtimeProfileVersion;
    }

    public void setRuntimeProfileVersion(String runtimeProfileVersion) {
        this.runtimeProfileVersion = runtimeProfileVersion;
    }

    public long getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(long occurredAt) {
        this.occurredAt = occurredAt;
    }

    public Map<String, Object> getFeatures() {
        return features;
    }

    public void setFeatures(Map<String, Object> features) {
        this.features = features == null ? new LinkedHashMap<>() : new LinkedHashMap<>(features);
    }

    public Map<String, Object> getAttributes() {
        return attributes;
    }

    public void setAttributes(Map<String, Object> attributes) {
        this.attributes =
                attributes == null ? new LinkedHashMap<>() : new LinkedHashMap<>(attributes);
    }
}
