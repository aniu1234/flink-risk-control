package com.qinyadan.risk.control.platform.api;

import java.time.LocalDateTime;

public record PlatformTenantLifecycleView(
        String taskId,
        String tenantId,
        String operation,
        String sourceStatus,
        String targetStatus,
        String status,
        String currentStepCode,
        LocalDateTime createdAt
) { }
