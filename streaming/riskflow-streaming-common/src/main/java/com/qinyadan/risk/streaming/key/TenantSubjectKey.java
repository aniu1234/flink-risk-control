package com.qinyadan.risk.streaming.key;

import com.qinyadan.risk.contracts.event.Event;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import java.io.Serial;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Stable Flink state key. Raw subject identifiers never enter state keys or logs. */
public record TenantSubjectKey(
        String tenantId,
        String workspaceId,
        String appId,
        String environment,
        String subjectType,
        String subjectIdHash)
        implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    public TenantSubjectKey {
        tenantId = required(tenantId, "tenantId");
        workspaceId = required(workspaceId, "workspaceId");
        appId = required(appId, "appId");
        environment = required(environment, "environment");
        subjectType = required(subjectType, "subjectType").toUpperCase();
        subjectIdHash = required(subjectIdHash, "subjectIdHash");
    }

    public static TenantSubjectKey from(EventEnvelope event) {
        event.validate();
        return new TenantSubjectKey(
                event.getTenantId(),
                event.getWorkspaceId(),
                event.getAppId(),
                event.getEnvironment(),
                event.getSubjectType(),
                sha256(event.getSubjectId()));
    }

    public static TenantSubjectKey from(Event event) {
        return new TenantSubjectKey(
                event.getTenantId(),
                event.getWorkspaceId(),
                event.getAppId(),
                event.getEnvironment(),
                event.getSubjectType(),
                sha256(event.getUserId()));
    }

    public String runtimeScope() {
        return String.join("|", tenantId, workspaceId, appId, environment);
    }

    public String stableKey() {
        return runtimeScope() + "|" + subjectType + "|" + subjectIdHash;
    }

    public static String sha256(String value) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(required(value, "subjectId").getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte item : digest) result.append(String.format("%02x", item));
            return result.toString();
        } catch (Exception failure) {
            throw new IllegalStateException("SHA-256 is unavailable", failure);
        }
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }
}
