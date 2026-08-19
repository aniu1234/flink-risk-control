package com.qinyadan.risk.control.identity.api;

import java.time.LocalDateTime;

public record AccountSessionView(
        String sessionId,
        String tenantId,
        String deviceName,
        String deviceFingerprint,
        String ipFingerprint,
        String sessionPurpose,
        boolean current,
        boolean active,
        LocalDateTime loginAt,
        LocalDateTime lastSeenAt,
        LocalDateTime expiresAt,
        LocalDateTime revokedAt
) { }
