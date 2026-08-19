package com.qinyadan.risk.contracts.runtime;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/** Immutable runtime snapshot distributed to online and streaming data planes. */
public record RuntimeProfile(
        String profileId,
        String tenantId,
        String workspaceId,
        String appId,
        String environment,
        String releaseId,
        String version,
        String status,
        long createdAt,
        List<RuleDefinition> rules)
        implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    public RuntimeProfile {
        rules = rules == null ? List.of() : List.copyOf(rules);
    }

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }

    public void validate() {
        require(profileId, "profileId");
        require(tenantId, "tenantId");
        require(workspaceId, "workspaceId");
        require(appId, "appId");
        require(environment, "environment");
        require(releaseId, "releaseId");
        require(version, "version");
        if (createdAt <= 0) {
            throw new IllegalArgumentException("createdAt must be positive");
        }
        for (RuleDefinition rule : rules) {
            if (isBlank(rule.ruleId()) || isBlank(rule.expression())) {
                throw new IllegalArgumentException("runtime profile contains an invalid rule");
            }
        }
    }

    private static void require(String value, String name) {
        if (isBlank(value)) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
