package com.qinyadan.risk.control.identity.api;

public record SessionView(
        String accessToken,
        String tokenType,
        String jti,
        long expiresInSeconds,
        String userId,
        String memberId,
        String tenantId,
        String workspaceId,
        String appId,
        String environment
) {
}
