package com.qinyadan.risk.contracts.decision;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Append-only decision fact emitted by online and streaming decision paths.
 */
public class DecisionFact implements Serializable {
    private static final long serialVersionUID = 1L;

    private String decisionId;
    private String eventId;
    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environment;
    private String subjectId;
    private String releaseId;
    private String runtimeProfileVersion;
    private RiskLevel riskLevel;
    private int riskScore;
    private String action;
    private long occurredAt;
    private long decidedAt;
    private List<String> matchedRuleIds = new ArrayList<>();
    private Map<String, Object> explanation = new LinkedHashMap<>();

    public void validate() {
        require(decisionId, "decisionId");
        require(eventId, "eventId");
        require(tenantId, "tenantId");
        require(workspaceId, "workspaceId");
        require(appId, "appId");
        require(environment, "environment");
        require(subjectId, "subjectId");
        require(runtimeProfileVersion, "runtimeProfileVersion");
        require(action, "action");
        if (riskLevel == null) {
            throw new IllegalArgumentException("riskLevel must not be null");
        }
        if (riskScore < 0 || riskScore > 100) {
            throw new IllegalArgumentException("riskScore must be between 0 and 100");
        }
    }

    private static void require(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    public String getDecisionId() { return decisionId; }
    public void setDecisionId(String decisionId) { this.decisionId = decisionId; }
    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public String getWorkspaceId() { return workspaceId; }
    public void setWorkspaceId(String workspaceId) { this.workspaceId = workspaceId; }
    public String getAppId() { return appId; }
    public void setAppId(String appId) { this.appId = appId; }
    public String getEnvironment() { return environment; }
    public void setEnvironment(String environment) { this.environment = environment; }
    public String getSubjectId() { return subjectId; }
    public void setSubjectId(String subjectId) { this.subjectId = subjectId; }
    public String getReleaseId() { return releaseId; }
    public void setReleaseId(String releaseId) { this.releaseId = releaseId; }
    public String getRuntimeProfileVersion() { return runtimeProfileVersion; }
    public void setRuntimeProfileVersion(String runtimeProfileVersion) { this.runtimeProfileVersion = runtimeProfileVersion; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public void setRiskLevel(RiskLevel riskLevel) { this.riskLevel = riskLevel; }
    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public long getOccurredAt() { return occurredAt; }
    public void setOccurredAt(long occurredAt) { this.occurredAt = occurredAt; }
    public long getDecidedAt() { return decidedAt; }
    public void setDecidedAt(long decidedAt) { this.decidedAt = decidedAt; }
    public List<String> getMatchedRuleIds() { return matchedRuleIds; }
    public void setMatchedRuleIds(List<String> matchedRuleIds) {
        this.matchedRuleIds = matchedRuleIds == null ? new ArrayList<>() : new ArrayList<>(matchedRuleIds);
    }
    public Map<String, Object> getExplanation() { return explanation; }
    public void setExplanation(Map<String, Object> explanation) {
        this.explanation = explanation == null ? new LinkedHashMap<>() : new LinkedHashMap<>(explanation);
    }
}
