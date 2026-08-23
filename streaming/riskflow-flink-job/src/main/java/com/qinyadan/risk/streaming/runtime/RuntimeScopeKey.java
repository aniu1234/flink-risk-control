package com.qinyadan.risk.streaming.runtime;

import java.io.Serial;
import java.io.Serializable;
import java.util.regex.Pattern;

/** Four-level runtime scope used as the broadcast-state key. */
public record RuntimeScopeKey(String tenantId, String workspaceId, String appId, String environment)
        implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    private static final Pattern SAFE_COMPONENT = Pattern.compile("[A-Za-z0-9._:-]{1,128}");

    public RuntimeScopeKey {
        tenantId = required(tenantId, "tenantId");
        workspaceId = required(workspaceId, "workspaceId");
        appId = required(appId, "appId");
        environment = required(environment, "environment");
    }

    public String stableKey() {
        return String.join("|", tenantId, workspaceId, appId, environment);
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        String normalized = value.trim();
        if (!SAFE_COMPONENT.matcher(normalized).matches()) {
            throw new IllegalArgumentException(field + " contains unsupported characters");
        }
        return normalized;
    }
}
