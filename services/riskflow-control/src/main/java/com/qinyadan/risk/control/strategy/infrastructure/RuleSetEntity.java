package com.qinyadan.risk.control.strategy.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("rule_set")
public class RuleSetEntity {
    @TableId(value = "rule_set_id", type = IdType.INPUT)
    private String ruleSetId;

    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environmentId;
    private String ruleSetCode;
    private String ruleSetName;
    private String scenario;
    private String purpose;
    private String status;

    @TableField("is_default_set")
    private Boolean defaultSet;

    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private Long activeVersionNo;
    private Long draftVersionNo;
    private String publishBlockedReason;
    private Long rollbackTargetVersionNo;
    private String tagsJson;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;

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

    public String getRuleSetCode() {
        return ruleSetCode;
    }

    public void setRuleSetCode(String v) {
        ruleSetCode = v;
    }

    public String getRuleSetName() {
        return ruleSetName;
    }

    public void setRuleSetName(String v) {
        ruleSetName = v;
    }

    public String getScenario() {
        return scenario;
    }

    public void setScenario(String v) {
        scenario = v;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String v) {
        purpose = v;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String v) {
        status = v;
    }

    public Boolean getDefaultSet() {
        return defaultSet;
    }

    public void setDefaultSet(Boolean v) {
        defaultSet = v;
    }

    public LocalDateTime getEffectiveFrom() {
        return effectiveFrom;
    }

    public void setEffectiveFrom(LocalDateTime v) {
        effectiveFrom = v;
    }

    public LocalDateTime getEffectiveTo() {
        return effectiveTo;
    }

    public void setEffectiveTo(LocalDateTime v) {
        effectiveTo = v;
    }

    public Long getActiveVersionNo() {
        return activeVersionNo;
    }

    public void setActiveVersionNo(Long v) {
        activeVersionNo = v;
    }

    public Long getDraftVersionNo() {
        return draftVersionNo;
    }

    public void setDraftVersionNo(Long v) {
        draftVersionNo = v;
    }

    public String getPublishBlockedReason() {
        return publishBlockedReason;
    }

    public void setPublishBlockedReason(String v) {
        publishBlockedReason = v;
    }

    public Long getRollbackTargetVersionNo() {
        return rollbackTargetVersionNo;
    }

    public void setRollbackTargetVersionNo(Long v) {
        rollbackTargetVersionNo = v;
    }

    public String getTagsJson() {
        return tagsJson;
    }

    public void setTagsJson(String v) {
        tagsJson = v;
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
