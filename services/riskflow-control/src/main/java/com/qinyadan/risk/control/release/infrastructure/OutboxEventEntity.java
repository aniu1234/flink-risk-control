package com.qinyadan.risk.control.release.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("outbox_event")
public class OutboxEventEntity {
    @TableId(value = "outbox_id", type = IdType.INPUT) private String outboxId;
    private String tenantId;
    private String appId;
    private String environmentId;
    private String aggregateType;
    private String aggregateId;
    private String eventType;
    private String eventKey;
    private String payloadJson;
    private String status;
    private LocalDateTime availableAt;
    private LocalDateTime publishedAt;
    private Integer retryCount;
    private String lastError;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;

    public String getOutboxId() { return outboxId; }
    public void setOutboxId(String v) { outboxId = v; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String v) { tenantId = v; }
    public String getAppId() { return appId; }
    public void setAppId(String v) { appId = v; }
    public String getEnvironmentId() { return environmentId; }
    public void setEnvironmentId(String v) { environmentId = v; }
    public String getAggregateType() { return aggregateType; }
    public void setAggregateType(String v) { aggregateType = v; }
    public String getAggregateId() { return aggregateId; }
    public void setAggregateId(String v) { aggregateId = v; }
    public String getEventType() { return eventType; }
    public void setEventType(String v) { eventType = v; }
    public String getEventKey() { return eventKey; }
    public void setEventKey(String v) { eventKey = v; }
    public String getPayloadJson() { return payloadJson; }
    public void setPayloadJson(String v) { payloadJson = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { status = v; }
    public LocalDateTime getAvailableAt() { return availableAt; }
    public void setAvailableAt(LocalDateTime v) { availableAt = v; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime v) { publishedAt = v; }
    public Integer getRetryCount() { return retryCount; }
    public void setRetryCount(Integer v) { retryCount = v; }
    public String getLastError() { return lastError; }
    public void setLastError(String v) { lastError = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { createdAt = v; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String v) { createdBy = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { updatedAt = v; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String v) { updatedBy = v; }
    public Long getRowVersion() { return rowVersion; }
    public void setRowVersion(Long v) { rowVersion = v; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String v) { requestId = v; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String v) { traceId = v; }
}
