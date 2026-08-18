package com.qinyadan.risk.control.identity.api;

import java.time.LocalDateTime;

public record PermissionView(
        String permissionId,
        String tenantId,
        String permissionCode,
        String resourceDomain,
        String action,
        String effect,
        String description,
        LocalDateTime createdAt
) {
}
