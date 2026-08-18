package com.qinyadan.risk.control.audit.application;

import com.qinyadan.risk.platform.context.TenantContext;

public record AuditCommand(
        TenantContext context,
        String resourceType,
        String resourceId,
        String operation,
        String requestMethod,
        String requestUri,
        int httpStatus,
        String reason,
        String beforeState,
        String afterState,
        String requestId,
        String traceId
) {
}
