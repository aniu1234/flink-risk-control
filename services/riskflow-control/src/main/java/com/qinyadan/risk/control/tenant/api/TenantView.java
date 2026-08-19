package com.qinyadan.risk.control.tenant.api;

import java.time.LocalDateTime;

public class TenantView {
    private String tenantId;
    private String tenantCode;
    private String tenantName;
    private String displayName;
    private String tenantType;
    private String tenantTier;
    private String isolationLevel;
    private String status;
    private String region;
    private String timezone;
    private String contactName;
    private String contactEmail;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public TenantView(
            String tenantId,
            String tenantCode,
            String tenantName,
            String displayName,
            String tenantType,
            String tenantTier,
            String isolationLevel,
            String status,
            String region,
            String timezone,
            String contactName,
            String contactEmail,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        this.tenantId = tenantId;
        this.tenantCode = tenantCode;
        this.tenantName = tenantName;
        this.displayName = displayName;
        this.tenantType = tenantType;
        this.tenantTier = tenantTier;
        this.isolationLevel = isolationLevel;
        this.status = status;
        this.region = region;
        this.timezone = timezone;
        this.contactName = contactName;
        this.contactEmail = contactEmail;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getTenantCode() {
        return tenantCode;
    }

    public String getTenantName() {
        return tenantName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getTenantType() {
        return tenantType;
    }

    public String getTenantTier() {
        return tenantTier;
    }

    public String getIsolationLevel() {
        return isolationLevel;
    }

    public String getStatus() {
        return status;
    }

    public String getRegion() {
        return region;
    }

    public String getTimezone() {
        return timezone;
    }

    public String getContactName() {
        return contactName;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
