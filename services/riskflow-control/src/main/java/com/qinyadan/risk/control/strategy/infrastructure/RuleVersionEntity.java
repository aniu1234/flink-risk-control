package com.qinyadan.risk.control.strategy.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("rule_version")
public class RuleVersionEntity {
    @TableId(value = "rule_version_id", type = IdType.INPUT)
    private String ruleVersionId;

    private String ruleId;
    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environmentId;
    private Long versionNo;
    private String sourceVersionId;
    private String dslLanguage;
    private String dslText;
    private String compiledIrJson;
    private String compiledChecksum;
    private String actionJson;
    private String featureRefsJson;
    private String inputValidationSchema;
    private BigDecimal dryRunPassRate;
    private BigDecimal unitTestPassRate;
    private String compiledRuntimeVersion;
    private String status;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private String releaseSnapshotId;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private String publishForApprovalReason;
    private String rollbackGroup;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;

    public String getRuleVersionId() {
        return ruleVersionId;
    }

    public void setRuleVersionId(String v) {
        ruleVersionId = v;
    }

    public String getRuleId() {
        return ruleId;
    }

    public void setRuleId(String v) {
        ruleId = v;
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

    public Long getVersionNo() {
        return versionNo;
    }

    public void setVersionNo(Long v) {
        versionNo = v;
    }

    public String getSourceVersionId() {
        return sourceVersionId;
    }

    public void setSourceVersionId(String v) {
        sourceVersionId = v;
    }

    public String getDslLanguage() {
        return dslLanguage;
    }

    public void setDslLanguage(String v) {
        dslLanguage = v;
    }

    public String getDslText() {
        return dslText;
    }

    public void setDslText(String v) {
        dslText = v;
    }

    public String getCompiledIrJson() {
        return compiledIrJson;
    }

    public void setCompiledIrJson(String v) {
        compiledIrJson = v;
    }

    public String getCompiledChecksum() {
        return compiledChecksum;
    }

    public void setCompiledChecksum(String v) {
        compiledChecksum = v;
    }

    public String getActionJson() {
        return actionJson;
    }

    public void setActionJson(String v) {
        actionJson = v;
    }

    public String getFeatureRefsJson() {
        return featureRefsJson;
    }

    public void setFeatureRefsJson(String v) {
        featureRefsJson = v;
    }

    public String getInputValidationSchema() {
        return inputValidationSchema;
    }

    public void setInputValidationSchema(String v) {
        inputValidationSchema = v;
    }

    public BigDecimal getDryRunPassRate() {
        return dryRunPassRate;
    }

    public void setDryRunPassRate(BigDecimal v) {
        dryRunPassRate = v;
    }

    public BigDecimal getUnitTestPassRate() {
        return unitTestPassRate;
    }

    public void setUnitTestPassRate(BigDecimal v) {
        unitTestPassRate = v;
    }

    public String getCompiledRuntimeVersion() {
        return compiledRuntimeVersion;
    }

    public void setCompiledRuntimeVersion(String v) {
        compiledRuntimeVersion = v;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String v) {
        status = v;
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

    public String getReleaseSnapshotId() {
        return releaseSnapshotId;
    }

    public void setReleaseSnapshotId(String v) {
        releaseSnapshotId = v;
    }

    public String getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(String v) {
        approvedBy = v;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(LocalDateTime v) {
        approvedAt = v;
    }

    public String getPublishForApprovalReason() {
        return publishForApprovalReason;
    }

    public void setPublishForApprovalReason(String v) {
        publishForApprovalReason = v;
    }

    public String getRollbackGroup() {
        return rollbackGroup;
    }

    public void setRollbackGroup(String v) {
        rollbackGroup = v;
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
