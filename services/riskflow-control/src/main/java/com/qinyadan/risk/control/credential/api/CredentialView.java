package com.qinyadan.risk.control.credential.api;

import java.time.LocalDateTime;
import java.util.List;

public record CredentialView(
        String credentialId,
        String tenantId,
        String workspaceId,
        String appId,
        String environmentId,
        String credentialName,
        String keyId,
        String credentialType,
        String secretVersion,
        List<String> scopes,
        Integer rateLimitPerMinute,
        Integer rateLimitPerHour,
        Integer rotateIntervalDays,
        LocalDateTime lastRotatedAt,
        LocalDateTime nextRotateAt,
        LocalDateTime validFrom,
        LocalDateTime validTo,
        String status,
        LocalDateTime disabledAt,
        String disableReason,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
