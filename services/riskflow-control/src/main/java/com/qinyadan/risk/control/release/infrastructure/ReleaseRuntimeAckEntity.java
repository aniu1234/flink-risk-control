package com.qinyadan.risk.control.release.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("release_runtime_ack")
public class ReleaseRuntimeAckEntity {
    @TableId(value = "ack_id", type = IdType.INPUT)
    private String ackId;

    private String releaseId;
    private String tenantId;
    private String runtimeType;
    private String instanceId;
    private String stage;
    private String status;
    private String runtimeVersion;
    private String message;
    private LocalDateTime receivedAt;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;

    public String getAckId() {
        return ackId;
    }

    public void setAckId(String v) {
        ackId = v;
    }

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

    public String getRuntimeType() {
        return runtimeType;
    }

    public void setRuntimeType(String v) {
        runtimeType = v;
    }

    public String getInstanceId() {
        return instanceId;
    }

    public void setInstanceId(String v) {
        instanceId = v;
    }

    public String getStage() {
        return stage;
    }

    public void setStage(String v) {
        stage = v;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String v) {
        status = v;
    }

    public String getRuntimeVersion() {
        return runtimeVersion;
    }

    public void setRuntimeVersion(String v) {
        runtimeVersion = v;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String v) {
        message = v;
    }

    public LocalDateTime getReceivedAt() {
        return receivedAt;
    }

    public void setReceivedAt(LocalDateTime v) {
        receivedAt = v;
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

    public void setCreatedBy(String v) {
        createdBy = v;
    }

    public String getCreatedBy() {
        return createdBy;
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
