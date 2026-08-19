package com.qinyadan.risk.online.infrastructure;

import com.qinyadan.risk.contracts.decision.DecisionRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

final class DecisionRedisKeys {
    private static final String PREFIX = "riskflow:online:decision:v1:";
    private static final String FEATURE_PREFIX = "riskflow:online:feature:v1:";

    private DecisionRedisKeys() {}

    static String result(DecisionRequest request) {
        return PREFIX
                + segment(request.getTenantId())
                + ":"
                + segment(request.getWorkspaceId())
                + ":"
                + segment(request.getAppId())
                + ":"
                + segment(request.getEnvironment())
                + ":"
                + sha256(request.getRequestId());
    }

    static String lock(DecisionRequest request) {
        return result(request) + ":lock";
    }

    static String features(DecisionRequest request) {
        return FEATURE_PREFIX
                + segment(request.getTenantId())
                + ":"
                + segment(request.getWorkspaceId())
                + ":"
                + segment(request.getAppId())
                + ":"
                + segment(request.getEnvironment())
                + ":"
                + sha256(request.getSubjectId());
    }

    private static String segment(String value) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException("redis key scope must not be blank");
        return value.replace(":", "_");
    }

    private static String sha256(String value) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte item : digest) result.append(String.format("%02x", item));
            return result.toString();
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 is unavailable", unavailable);
        }
    }
}
