package com.qinyadan.risk.streaming.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.RiskLevel;
import com.qinyadan.risk.contracts.release.RuntimeCommand;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RuntimeCommandDecoderTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RuntimeCommandDecoder decoder = new RuntimeCommandDecoder();

    @Test
    void verifiesScopeChecksumAndCompilesRules() throws Exception {
        DecodedRuntimeCommand decoded = decoder.decode(command("CONFIG_PREPARE_REQUESTED", 7));

        assertEquals(7, decoded.snapshot().version());
        assertEquals("tenant-a", decoded.snapshot().scope().tenantId());
        assertEquals(RiskLevel.CRITICAL, decoded.snapshot().rules().get(0).riskLevel());
        assertEquals(90, decoded.snapshot().rules().get(0).weight());
    }

    @Test
    void rejectsACommandWhoseContentWasTamperedWith() throws Exception {
        RuntimeCommand valid = command("CONFIG_PREPARE_REQUESTED", 7);
        Map<String, Object> envelope = objectMapper.readValue(valid.payloadJson(), Map.class);
        envelope.put("contentSha256", "bad-checksum");
        RuntimeCommand tampered =
                new RuntimeCommand(
                        valid.eventKey(),
                        valid.eventType(),
                        objectMapper.writeValueAsString(envelope));

        assertThrows(IllegalArgumentException.class, () -> decoder.decode(tampered));
        RuntimeCommandIdentity identity = decoder.identity(tampered);
        assertEquals("release-1", identity.releaseId());
        assertEquals("workspace-a", identity.scope().workspaceId());
        assertEquals("READY", identity.stage());
    }

    @Test
    void recognizesExplicitRollbackAsAnActiveStage() throws Exception {
        RuntimeCommand command = command("CONFIG_ROLLBACK_REQUESTED", 6);

        DecodedRuntimeCommand decoded = decoder.decode(command);

        assertEquals(true, decoded.rollback());
        assertEquals(true, decoded.activate());
        assertEquals("ACTIVE", decoder.identity(command).stage());
    }

    RuntimeCommand command(String eventType, long version) throws Exception {
        return command(eventType, version, false);
    }

    RuntimeCommand command(String eventType, long version, boolean rollback) throws Exception {
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("ruleId", "rule-1");
        rule.put("ruleCode", "LOGIN_FAILURE_BLOCK");
        rule.put("ruleType", "CEP");
        rule.put("dslText", "patternType == \"LOGIN_FAILURE\" && failCount >= 3");
        rule.put("riskLevel", "CRITICAL");
        rule.put("actionRecommendation", "BLOCK");
        rule.put("priority", 10);
        rule.put("riskScoreWeight", 90);
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("schemaVersion", "runtime-profile.v1");
        content.put("snapshotVersion", version);
        content.put("tenantId", "tenant-a");
        content.put("workspaceId", "workspace-a");
        content.put("appId", "app-a");
        content.put("environmentId", "PROD");
        content.put("failPolicy", "FAIL_CLOSED");
        content.put("staticFailAction", "REVIEW");
        content.put("rules", List.of(rule));
        String contentJson = objectMapper.writeValueAsString(content);
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("releaseId", "release-1");
        envelope.put("snapshotId", "snapshot-1");
        envelope.put("snapshotVersion", version);
        envelope.put("releaseType", rollback ? "ROLLBACK" : "FULL");
        envelope.put("contentSha256", sha256(contentJson));
        envelope.put("contentJson", contentJson);
        envelope.put(
                "scope",
                Map.of(
                        "tenantId", "tenant-a",
                        "workspaceId", "workspace-a",
                        "appId", "app-a",
                        "environmentId", "PROD"));
        return new RuntimeCommand(
                "release-1:" + eventType, eventType, objectMapper.writeValueAsString(envelope));
    }

    private static String sha256(String value) throws Exception {
        byte[] digest =
                MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();
        for (byte item : digest) result.append(String.format("%02x", item));
        return result.toString();
    }
}
