package com.qinyadan.risk.platform.context;

import java.io.Serial;
import java.io.Serializable;

/** Trusted platform-operator identity without tenant resource scope. */
public record PlatformContext(String subjectId) implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    public PlatformContext {
        if (subjectId == null || subjectId.isBlank()) {
            throw new IllegalArgumentException("subjectId must not be blank");
        }
        subjectId = subjectId.trim();
    }

    public static PlatformContext fromTrustedClaims(String subjectId) {
        return new PlatformContext(subjectId);
    }
}
