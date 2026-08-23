package com.qinyadan.risk.control.tenant.domain;

import java.util.Map;
import java.util.Set;

public final class TenantLifecycleStateMachine {
    private static final Map<String, Set<String>> TARGETS =
            Map.of(
                    "PAUSE", Set.of("ACTIVE", "TRIAL"),
                    "SUSPEND", Set.of("ACTIVE", "TRIAL", "PAUSED", "RESTRICTED"),
                    "RESUME", Set.of("PAUSED", "SUSPENDED", "RESTRICTED"));

    private TenantLifecycleStateMachine() {}

    public static String requireTenantTarget(String operation, String sourceStatus) {
        String normalizedOperation = require(operation, "operation").toUpperCase();
        String normalizedSource = require(sourceStatus, "sourceStatus").toUpperCase();
        if ("SUSPEND".equals(normalizedOperation)
                || (("SUSPENDED".equals(normalizedSource) || "RESTRICTED".equals(normalizedSource))
                        && "RESUME".equals(normalizedOperation))) {
            throw new IllegalStateException(
                    "tenant operation requires platform governance: " + normalizedOperation);
        }
        return requireTarget(normalizedOperation, normalizedSource);
    }

    public static String requirePlatformTarget(String operation, String sourceStatus) {
        return requireTarget(operation, sourceStatus);
    }

    public static String requireTarget(String operation, String sourceStatus) {
        String normalizedOperation = require(operation, "operation").toUpperCase();
        String normalizedSource = require(sourceStatus, "sourceStatus").toUpperCase();
        Set<String> sources = TARGETS.get(normalizedOperation);
        if (sources == null || !sources.contains(normalizedSource)) {
            throw new IllegalStateException(
                    "tenant cannot " + normalizedOperation + " from status " + normalizedSource);
        }
        return switch (normalizedOperation) {
            case "PAUSE" -> "PAUSED";
            case "SUSPEND" -> "SUSPENDED";
            case "RESUME" -> "ACTIVE";
            default ->
                    throw new IllegalArgumentException(
                            "unsupported lifecycle operation: " + normalizedOperation);
        };
    }

    private static String require(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }
}
