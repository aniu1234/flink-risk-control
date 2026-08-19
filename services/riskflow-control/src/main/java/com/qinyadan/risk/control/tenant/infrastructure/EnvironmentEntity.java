package com.qinyadan.risk.control.tenant.infrastructure;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("app_environment")
public class EnvironmentEntity {
    @TableId(value = "environment_id", type = IdType.INPUT)
    private String environmentId;

    private String tenantId;
    private String appId;
    private String workspaceId;
    private String environment;
    private String decisionMode;
    private String failPolicy;
    private String staticFailAction;
    private String activeSnapshotId;
    private Long activeSnapshotVersion;
    private Integer decisionTimeoutMs;
    private Integer maxQps;
    private Integer maxBurst;
    private Integer queueTimeoutMs;
    private Integer circuitBreakerWindowSec;
    private Integer failureThreshold;
    private String routingNamespace;
    private String resourceRouteId;
    private String allowedClientsJson;
    private String ipRegionRestriction;
    private Boolean maintenanceMode;
    private String status;
    private String rowStatus;
    private LocalDateTime createdAt;
    private String createdBy;
    private LocalDateTime updatedAt;
    private String updatedBy;
    private Long rowVersion;
    private String requestId;
    private String traceId;
    private String sourceRequestId;

    public String getEnvironmentId() {
        return environmentId;
    }

    public void setEnvironmentId(String environmentId) {
        this.environmentId = environmentId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getEnvironment() {
        return environment;
    }

    public void setEnvironment(String environment) {
        this.environment = environment;
    }

    public String getDecisionMode() {
        return decisionMode;
    }

    public void setDecisionMode(String decisionMode) {
        this.decisionMode = decisionMode;
    }

    public String getFailPolicy() {
        return failPolicy;
    }

    public void setFailPolicy(String failPolicy) {
        this.failPolicy = failPolicy;
    }

    public String getStaticFailAction() {
        return staticFailAction;
    }

    public void setStaticFailAction(String staticFailAction) {
        this.staticFailAction = staticFailAction;
    }

    public String getActiveSnapshotId() {
        return activeSnapshotId;
    }

    public void setActiveSnapshotId(String activeSnapshotId) {
        this.activeSnapshotId = activeSnapshotId;
    }

    public Long getActiveSnapshotVersion() {
        return activeSnapshotVersion;
    }

    public void setActiveSnapshotVersion(Long activeSnapshotVersion) {
        this.activeSnapshotVersion = activeSnapshotVersion;
    }

    public Integer getDecisionTimeoutMs() {
        return decisionTimeoutMs;
    }

    public void setDecisionTimeoutMs(Integer decisionTimeoutMs) {
        this.decisionTimeoutMs = decisionTimeoutMs;
    }

    public Integer getMaxQps() {
        return maxQps;
    }

    public void setMaxQps(Integer maxQps) {
        this.maxQps = maxQps;
    }

    public Integer getMaxBurst() {
        return maxBurst;
    }

    public void setMaxBurst(Integer maxBurst) {
        this.maxBurst = maxBurst;
    }

    public Integer getQueueTimeoutMs() {
        return queueTimeoutMs;
    }

    public void setQueueTimeoutMs(Integer queueTimeoutMs) {
        this.queueTimeoutMs = queueTimeoutMs;
    }

    public Integer getCircuitBreakerWindowSec() {
        return circuitBreakerWindowSec;
    }

    public void setCircuitBreakerWindowSec(Integer circuitBreakerWindowSec) {
        this.circuitBreakerWindowSec = circuitBreakerWindowSec;
    }

    public Integer getFailureThreshold() {
        return failureThreshold;
    }

    public void setFailureThreshold(Integer failureThreshold) {
        this.failureThreshold = failureThreshold;
    }

    public String getRoutingNamespace() {
        return routingNamespace;
    }

    public void setRoutingNamespace(String routingNamespace) {
        this.routingNamespace = routingNamespace;
    }

    public String getResourceRouteId() {
        return resourceRouteId;
    }

    public void setResourceRouteId(String resourceRouteId) {
        this.resourceRouteId = resourceRouteId;
    }

    public String getAllowedClientsJson() {
        return allowedClientsJson;
    }

    public void setAllowedClientsJson(String allowedClientsJson) {
        this.allowedClientsJson = allowedClientsJson;
    }

    public String getIpRegionRestriction() {
        return ipRegionRestriction;
    }

    public void setIpRegionRestriction(String ipRegionRestriction) {
        this.ipRegionRestriction = ipRegionRestriction;
    }

    public Boolean getMaintenanceMode() {
        return maintenanceMode;
    }

    public void setMaintenanceMode(Boolean maintenanceMode) {
        this.maintenanceMode = maintenanceMode;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getRowStatus() {
        return rowStatus;
    }

    public void setRowStatus(String rowStatus) {
        this.rowStatus = rowStatus;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }

    public Long getRowVersion() {
        return rowVersion;
    }

    public void setRowVersion(Long rowVersion) {
        this.rowVersion = rowVersion;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public String getSourceRequestId() {
        return sourceRequestId;
    }

    public void setSourceRequestId(String sourceRequestId) {
        this.sourceRequestId = sourceRequestId;
    }
}
