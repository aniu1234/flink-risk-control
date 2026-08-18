package com.qinyadan.risk.contracts.credential;

import java.util.List;

public record CredentialScope(
        String credentialId,
        String tenantId,
        String workspaceId,
        String appId,
        String environmentId,
        String credentialType,
        List<String> scopes,
        Integer rateLimitPerMinute,
        Integer rateLimitPerHour
) {
    public CredentialScope {
        scopes = scopes == null ? List.of() : List.copyOf(scopes);
    }
}
