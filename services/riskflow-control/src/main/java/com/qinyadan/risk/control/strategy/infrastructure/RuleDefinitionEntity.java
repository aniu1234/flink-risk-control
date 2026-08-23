package com.qinyadan.risk.control.strategy.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("rule_definition")
public class RuleDefinitionEntity {
    @TableId(value = "rule_id", type = IdType.INPUT)
    private String ruleId;

    private String ruleSetId;
    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environmentId;
    private String ruleCode;
    private String ruleName;
    private String ruleCategory;
    private String ruleType;
    private String riskLevel;
    private String actionRecommendation;
    private Integer priority;
    private Integer riskScoreWeight;
    private String status;
    private Long currentVersionNo;
    private Long activeVersionNo;
    private String description;
    private String rationale;
    private String riskSignals;
    private String riskThreshold;
    private Integer cooldownSec;
    private String targetSubjectTypes;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;

    public String getRuleId() {
        return ruleId;
    }

    public void setRuleId(String v) {
        ruleId = v;
    }

    public String getRuleSetId() {
        return ruleSetId;
    }

    public void setRuleSetId(String v) {
        ruleSetId = v;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String v) {
        tenantId = v;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String v) {
        workspaceId = v;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String v) {
        appId = v;
    }

    public String getEnvironmentId() {
        return environmentId;
    }

    public void setEnvironmentId(String v) {
        environmentId = v;
    }

    public String getRuleCode() {
        return ruleCode;
    }

    public void setRuleCode(String v) {
        ruleCode = v;
    }

    public String getRuleName() {
        return ruleName;
    }

    public void setRuleName(String v) {
        ruleName = v;
    }

    public String getRuleCategory() {
        return ruleCategory;
    }

    public void setRuleCategory(String v) {
        ruleCategory = v;
    }

    public String getRuleType() {
        return ruleType;
    }

    public void setRuleType(String v) {
        ruleType = v;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String v) {
        riskLevel = v;
    }

    public String getActionRecommendation() {
        return actionRecommendation;
    }

    public void setActionRecommendation(String v) {
        actionRecommendation = v;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer v) {
        priority = v;
    }

    public Integer getRiskScoreWeight() {
        return riskScoreWeight;
    }

    public void setRiskScoreWeight(Integer v) {
        riskScoreWeight = v;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String v) {
        status = v;
    }

    public Long getCurrentVersionNo() {
        return currentVersionNo;
    }

    public void setCurrentVersionNo(Long v) {
        currentVersionNo = v;
    }

    public Long getActiveVersionNo() {
        return activeVersionNo;
    }

    public void setActiveVersionNo(Long v) {
        activeVersionNo = v;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String v) {
        description = v;
    }

    public String getRationale() {
        return rationale;
    }

    public void setRationale(String v) {
        rationale = v;
    }

    public String getRiskSignals() {
        return riskSignals;
    }

    public void setRiskSignals(String v) {
        riskSignals = v;
    }

    public String getRiskThreshold() {
        return riskThreshold;
    }

    public void setRiskThreshold(String v) {
        riskThreshold = v;
    }

    public Integer getCooldownSec() {
        return cooldownSec;
    }

    public void setCooldownSec(Integer v) {
        cooldownSec = v;
    }

    public String getTargetSubjectTypes() {
        return targetSubjectTypes;
    }

    public void setTargetSubjectTypes(String v) {
        targetSubjectTypes = v;
    }

    public String getRowStatus() {
        return rowStatus;
    }

    public void setRowStatus(String v) {
        rowStatus = v;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime v) {
        createdAt = v;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String v) {
        createdBy = v;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime v) {
        updatedAt = v;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String v) {
        updatedBy = v;
    }

    public Long getRowVersion() {
        return rowVersion;
    }

    public void setRowVersion(Long v) {
        rowVersion = v;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String v) {
        requestId = v;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String v) {
        traceId = v;
    }
}
