package com.qinyadan.risk.control.identity.api;

public record CreateSessionRequest(
        String memberId,
        String workspaceId,
        String appId,
        String environment,
        String sessionPurpose,
        Long expiresInSeconds,
        String identityProvider,
        String providerSubject
) {
}
