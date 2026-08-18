package com.qinyadan.risk.control.tenant.api;

import java.time.LocalDateTime;

public record ApplicationView(
        String appId,
        String tenantId,
        String workspaceId,
        String appCode,
        String appName,
        String appType,
        String timezone,
        String defaultSubjectType,
        String industry,
        Boolean sandbox,
        Boolean demo,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
