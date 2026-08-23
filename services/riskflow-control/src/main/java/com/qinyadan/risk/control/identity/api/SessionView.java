package com.qinyadan.risk.control.identity.api;

public record SessionView(
        String accessToken,
        String refreshToken,
        String tokenType,
        String jti,
        long expiresInSeconds,
        long refreshExpiresInSeconds,
        String actorType,
        String userId,
        String memberId,
        String tenantId,
        String workspaceId,
        String appId,
        String environment) {}
