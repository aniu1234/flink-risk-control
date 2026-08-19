package com.qinyadan.risk.control.identity.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.identity.api.CreateSessionRequest;
import com.qinyadan.risk.control.identity.application.SessionClientMetadata;
import com.qinyadan.risk.platform.id.RiskIds;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class IdentitySecurityEventRecorder {
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public void loginFailure(
            CreateSessionRequest request,
            SessionClientMetadata metadata,
            String reason,
            String requestId,
            String traceId) {
        String subject =
                request == null
                        ? "unknown"
                        : value(request.identityProvider())
                                + ":"
                                + value(request.providerSubject());
        jdbcTemplate.update(
                """
                INSERT INTO security_event
                    (security_event_id, tenant_id, event_type, risk_level, subject_id_hash,
                     source_ip_hash, device_fingerprint, policy, action, event_payload_json,
                     resolved, row_status, created_at, updated_at, row_version, request_id, trace_id)
                VALUES (?, NULL, 'LOGIN_FAIL', 'MEDIUM', ?, ?, ?, 'IDENTITY_EXCHANGE', 'BLOCKED', ?,
                        0, 'ACTIVE', ?, ?, 1, ?, ?)
                """,
                RiskIds.relationId(),
                hash(subject),
                metadata.loginIpHash(),
                metadata.deviceIdHash(),
                json(
                        Map.of(
                                "reason",
                                safe(reason),
                                "identityProvider",
                                request == null ? "unknown" : value(request.identityProvider()))),
                LocalDateTime.now(),
                LocalDateTime.now(),
                requestId,
                traceId);
    }

    public void accountRecovery(
            String identifier, boolean accepted, String requestId, String traceId) {
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update(
                """
                INSERT INTO security_event
                    (security_event_id, tenant_id, event_type, risk_level, subject_id_hash,
                     policy, action, event_payload_json, resolved, row_status,
                     created_at, updated_at, row_version, request_id, trace_id)
                VALUES (?, NULL, 'ACCOUNT_RECOVERY', 'HIGH', ?, 'OFFLINE_RECOVERY_CODE', ?, ?,
                        0, 'ACTIVE', ?, ?, 1, ?, ?)
                """,
                RiskIds.relationId(),
                hash(value(identifier)),
                accepted ? "LOGGED" : "BLOCKED",
                json(Map.of("accepted", accepted)),
                now,
                now,
                requestId,
                traceId);
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("security event serialization failed", exception);
        }
    }

    private static String hash(String value) {
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("security subject hashing failed", exception);
        }
    }

    private static String safe(String value) {
        if (value == null || value.isBlank()) return "authentication rejected";
        return value.length() <= 255 ? value : value.substring(0, 255);
    }

    private static String value(String value) {
        return value == null || value.isBlank() ? "unknown" : value;
    }
}
