package com.qinyadan.risk.control.platform.api;

import java.time.LocalDateTime;

public record PlatformTenantView(
        String tenantId,
        String tenantCode,
        String tenantName,
        String displayName,
        String tenantType,
        String tenantTier,
        String isolationLevel,
        String status,
        String industry,
        String region,
        String timezone,
        String contactName,
        String contactEmail,
        String contactPhone,
        long workspaceCount,
        long applicationCount,
        long environmentCount,
        long memberCount,
        LocalDateTime trialEndAt,
        LocalDateTime activatedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) { }
