package com.qinyadan.risk.control.identity.api;

import java.time.LocalDateTime;

public record RoleView(
        String roleId,
        String tenantId,
        String roleCode,
        String name,
        String description,
        String scopeType,
        String status,
        LocalDateTime createdAt
) {
}
