package com.qinyadan.risk.control.release.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("config_release")
public class ConfigReleaseEntity {
    @TableId(value = "release_id", type = IdType.INPUT)
    private String releaseId;

    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environmentId;
    private String ruleSetId;
    private String releaseNo;
    private String releaseType;
    private String releaseStatus;
    private String sourceRuntimeSnapshotId;
    private String targetRuntimeSnapshotId;
    private String rolloutPlanJson;
    private String approveChannel;
    private String approvalFlowSnapshot;
    private LocalDateTime publishWindowStart;
    private LocalDateTime publishWindowEnd;
    private String expectedImpactTenantAppEnvs;
    private String executeLockOwner;
    private String rollbackTriggerCondition;
    private String releaseNote;
    private String deploymentStage;
    private Integer deploymentAttemptCount;
    private Integer maxDeploymentAttempts;
    private Integer ackTimeoutSeconds;
    private LocalDateTime ackDeadlineAt;
    private Boolean autoRollback;
    private String rollbackOfReleaseId;
    private String rollbackReleaseId;
    private String failureCode;
    private String failureMessage;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;

    public String getReleaseId() {
        return releaseId;
    }

    public void setReleaseId(String v) {
        releaseId = v;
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

    public String getRuleSetId() {
        return ruleSetId;
    }

    public void setRuleSetId(String v) {
        ruleSetId = v;
    }

    public String getReleaseNo() {
        return releaseNo;
    }

    public void setReleaseNo(String v) {
        releaseNo = v;
    }

    public String getReleaseType() {
        return releaseType;
    }

    public void setReleaseType(String v) {
        releaseType = v;
    }

    public String getReleaseStatus() {
        return releaseStatus;
    }

    public void setReleaseStatus(String v) {
        releaseStatus = v;
    }

    public String getSourceRuntimeSnapshotId() {
        return sourceRuntimeSnapshotId;
    }

    public void setSourceRuntimeSnapshotId(String v) {
        sourceRuntimeSnapshotId = v;
    }

    public String getTargetRuntimeSnapshotId() {
        return targetRuntimeSnapshotId;
    }

    public void setTargetRuntimeSnapshotId(String v) {
        targetRuntimeSnapshotId = v;
    }

    public String getRolloutPlanJson() {
        return rolloutPlanJson;
    }

    public void setRolloutPlanJson(String v) {
        rolloutPlanJson = v;
    }

    public String getApproveChannel() {
        return approveChannel;
    }

    public void setApproveChannel(String v) {
        approveChannel = v;
    }

    public String getApprovalFlowSnapshot() {
        return approvalFlowSnapshot;
    }

    public void setApprovalFlowSnapshot(String v) {
        approvalFlowSnapshot = v;
    }

    public LocalDateTime getPublishWindowStart() {
        return publishWindowStart;
    }

    public void setPublishWindowStart(LocalDateTime v) {
        publishWindowStart = v;
    }

    public LocalDateTime getPublishWindowEnd() {
        return publishWindowEnd;
    }

    public void setPublishWindowEnd(LocalDateTime v) {
        publishWindowEnd = v;
    }

    public String getExpectedImpactTenantAppEnvs() {
        return expectedImpactTenantAppEnvs;
    }

    public void setExpectedImpactTenantAppEnvs(String v) {
        expectedImpactTenantAppEnvs = v;
    }

    public String getExecuteLockOwner() {
        return executeLockOwner;
    }

    public void setExecuteLockOwner(String v) {
        executeLockOwner = v;
    }

    public String getRollbackTriggerCondition() {
        return rollbackTriggerCondition;
    }

    public void setRollbackTriggerCondition(String v) {
        rollbackTriggerCondition = v;
    }

    public String getReleaseNote() {
        return releaseNote;
    }

    public void setReleaseNote(String v) {
        releaseNote = v;
    }

    public String getDeploymentStage() {
        return deploymentStage;
    }

    public void setDeploymentStage(String v) {
        deploymentStage = v;
    }

    public Integer getDeploymentAttemptCount() {
        return deploymentAttemptCount;
    }

    public void setDeploymentAttemptCount(Integer v) {
        deploymentAttemptCount = v;
    }

    public Integer getMaxDeploymentAttempts() {
        return maxDeploymentAttempts;
    }

    public void setMaxDeploymentAttempts(Integer v) {
        maxDeploymentAttempts = v;
    }

    public Integer getAckTimeoutSeconds() {
        return ackTimeoutSeconds;
    }

    public void setAckTimeoutSeconds(Integer v) {
        ackTimeoutSeconds = v;
    }

    public LocalDateTime getAckDeadlineAt() {
        return ackDeadlineAt;
    }

    public void setAckDeadlineAt(LocalDateTime v) {
        ackDeadlineAt = v;
    }

    public Boolean getAutoRollback() {
        return autoRollback;
    }

    public void setAutoRollback(Boolean v) {
        autoRollback = v;
    }

    public String getRollbackOfReleaseId() {
        return rollbackOfReleaseId;
    }

    public void setRollbackOfReleaseId(String v) {
        rollbackOfReleaseId = v;
    }

    public String getRollbackReleaseId() {
        return rollbackReleaseId;
    }

    public void setRollbackReleaseId(String v) {
        rollbackReleaseId = v;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public void setFailureCode(String v) {
        failureCode = v;
    }

    public String getFailureMessage() {
        return failureMessage;
    }

    public void setFailureMessage(String v) {
        failureMessage = v;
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
