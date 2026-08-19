package com.qinyadan.risk.control.identity.infrastructure;

import com.qinyadan.risk.control.identity.application.SessionClientMetadata;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

public final class SessionClientMetadataFactory {
    private SessionClientMetadataFactory() {}

    public static SessionClientMetadata from(HttpServletRequest request) {
        String userAgent = value(request.getHeader("User-Agent"), "unknown-agent");
        String deviceId = value(request.getHeader("X-RiskFlow-Device-Id"), userAgent);
        String deviceName = safeName(request.getHeader("X-RiskFlow-Device-Name"));
        return new SessionClientMetadata(
                hash(deviceId),
                deviceName,
                hash(value(request.getRemoteAddr(), "unknown-ip")),
                hash(userAgent));
    }

    private static String safeName(String value) {
        if (value == null || value.isBlank()) return "Unknown device";
        String sanitized = value.replaceAll("[\\r\\n\\t]", " ").trim();
        return sanitized.length() <= 128 ? sanitized : sanitized.substring(0, 128);
    }

    private static String hash(String value) {
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("session metadata hashing failed", exception);
        }
    }

    private static String value(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
