package com.qinyadan.risk.control.audit.application;

import com.qinyadan.risk.platform.context.PlatformContext;
import com.qinyadan.risk.platform.context.TenantContext;

public record AuditCommand(
        String tenantId,
        String workspaceId,
        String appId,
        String environmentId,
        String actorUserId,
        String actorType,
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
        String traceId) {

    public AuditCommand(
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
            String traceId) {
        this(
                context.getTenantId(),
                context.getWorkspaceId(),
                context.getAppId(),
                context.getEnvironment(),
                context.getSubjectId(),
                "USER",
                resourceType,
                resourceId,
                operation,
                requestMethod,
                requestUri,
                httpStatus,
                reason,
                beforeState,
                afterState,
                requestId,
                traceId);
    }

    public static AuditCommand forPlatform(
            PlatformContext context,
            String targetTenantId,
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
            String traceId) {
        return new AuditCommand(
                targetTenantId,
                null,
                null,
                null,
                context.subjectId(),
                "PLATFORM",
                resourceType,
                resourceId,
                operation,
                requestMethod,
                requestUri,
                httpStatus,
                reason,
                beforeState,
                afterState,
                requestId,
                traceId);
    }
}
