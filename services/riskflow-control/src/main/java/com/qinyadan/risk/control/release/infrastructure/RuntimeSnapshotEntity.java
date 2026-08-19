package com.qinyadan.risk.control.release.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("runtime_snapshot")
public class RuntimeSnapshotEntity {
    @TableId(value = "snapshot_id", type = IdType.INPUT)
    private String snapshotId;

    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environmentId;
    private String releaseId;
    private Long snapshotVersion;
    private String snapshotType;
    private String contentUri;
    private Long contentSizeBytes;
    private String contentSha256;
    private String schemaVersion;
    private String buildId;
    private String buildImageTag;
    private String snapshotStatus;
    private LocalDateTime activatedAt;
    private LocalDateTime deactivatedAt;
    private Integer maxRuleCount;
    private Integer ruleSetCount;
    private String featureFlagsJson;
    private String releaseNote;
    private LocalDateTime compiledAt;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;

    public String getSnapshotId() {
        return snapshotId;
    }

    public void setSnapshotId(String v) {
        snapshotId = v;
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

    public String getReleaseId() {
        return releaseId;
    }

    public void setReleaseId(String v) {
        releaseId = v;
    }

    public Long getSnapshotVersion() {
        return snapshotVersion;
    }

    public void setSnapshotVersion(Long v) {
        snapshotVersion = v;
    }

    public String getSnapshotType() {
        return snapshotType;
    }

    public void setSnapshotType(String v) {
        snapshotType = v;
    }

    public String getContentUri() {
        return contentUri;
    }

    public void setContentUri(String v) {
        contentUri = v;
    }

    public Long getContentSizeBytes() {
        return contentSizeBytes;
    }

    public void setContentSizeBytes(Long v) {
        contentSizeBytes = v;
    }

    public String getContentSha256() {
        return contentSha256;
    }

    public void setContentSha256(String v) {
        contentSha256 = v;
    }

    public String getSchemaVersion() {
        return schemaVersion;
    }

    public void setSchemaVersion(String v) {
        schemaVersion = v;
    }

    public String getBuildId() {
        return buildId;
    }

    public void setBuildId(String v) {
        buildId = v;
    }

    public String getBuildImageTag() {
        return buildImageTag;
    }

    public void setBuildImageTag(String v) {
        buildImageTag = v;
    }

    public String getSnapshotStatus() {
        return snapshotStatus;
    }

    public void setSnapshotStatus(String v) {
        snapshotStatus = v;
    }

    public LocalDateTime getActivatedAt() {
        return activatedAt;
    }

    public void setActivatedAt(LocalDateTime v) {
        activatedAt = v;
    }

    public LocalDateTime getDeactivatedAt() {
        return deactivatedAt;
    }

    public void setDeactivatedAt(LocalDateTime v) {
        deactivatedAt = v;
    }

    public Integer getMaxRuleCount() {
        return maxRuleCount;
    }

    public void setMaxRuleCount(Integer v) {
        maxRuleCount = v;
    }

    public Integer getRuleSetCount() {
        return ruleSetCount;
    }

    public void setRuleSetCount(Integer v) {
        ruleSetCount = v;
    }

    public String getFeatureFlagsJson() {
        return featureFlagsJson;
    }

    public void setFeatureFlagsJson(String v) {
        featureFlagsJson = v;
    }

    public String getReleaseNote() {
        return releaseNote;
    }

    public void setReleaseNote(String v) {
        releaseNote = v;
    }

    public LocalDateTime getCompiledAt() {
        return compiledAt;
    }

    public void setCompiledAt(LocalDateTime v) {
        compiledAt = v;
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
