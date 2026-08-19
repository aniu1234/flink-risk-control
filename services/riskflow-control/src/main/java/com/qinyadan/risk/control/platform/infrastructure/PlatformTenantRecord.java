package com.qinyadan.risk.control.platform.infrastructure;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PlatformTenantRecord {
    private String tenantId;
    private String tenantCode;
    private String tenantName;
    private String displayName;
    private String tenantType;
    private String tenantTier;
    private String isolationLevel;
    private String status;
    private String industry;
    private String region;
    private String timezone;
    private String contactName;
    private String contactEmail;
    private String contactPhone;
    private long workspaceCount;
    private long applicationCount;
    private long environmentCount;
    private long memberCount;
    private LocalDateTime trialEndAt;
    private LocalDateTime activatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
