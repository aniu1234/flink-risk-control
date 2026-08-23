package com.qinyadan.risk.streaming.runtime;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.RiskLevel;
import com.qinyadan.risk.contracts.release.RuntimeCommand;
import com.qinyadan.risk.kernel.compiler.AviatorRuleCompiler;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Verifies and compiles the immutable control-plane snapshot before broadcast-state mutation. */
public final class RuntimeCommandDecoder {
    private static final Set<String> EVENTS =
            Set.of(
                    "CONFIG_PREPARE_REQUESTED",
                    "CONFIG_ACTIVATE_REQUESTED",
                    "CONFIG_ROLLBACK_REQUESTED");
    private static final Set<String> ACTIONS =
            Set.of("ALLOW", "WARN", "VERIFY", "REVIEW", "LIMIT", "DISABLE", "BLOCK");
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AviatorRuleCompiler compiler = new AviatorRuleCompiler();

    public DecodedRuntimeCommand decode(RuntimeCommand command) {
        try {
            String eventType = required(command.eventType(), "eventType").toUpperCase(Locale.ROOT);
            if (!EVENTS.contains(eventType)) {
                throw new IllegalArgumentException("unsupported runtime command: " + eventType);
            }
            JsonNode envelope = objectMapper.readTree(command.payloadJson());
            String contentJson = required(envelope, "contentJson");
            if (!required(envelope, "contentSha256").equals(sha256(contentJson))) {
                throw new IllegalArgumentException("runtime snapshot checksum mismatch");
            }
            JsonNode content = objectMapper.readTree(contentJson);
            if (!"runtime-profile.v1".equals(required(content, "schemaVersion"))) {
                throw new IllegalArgumentException("unsupported runtime snapshot schemaVersion");
            }
            JsonNode scope = envelope.path("scope");
            RuntimeScopeKey scopeKey =
                    new RuntimeScopeKey(
                            required(scope, "tenantId"),
                            required(scope, "workspaceId"),
                            required(scope, "appId"),
                            required(scope, "environmentId"));
            assertContentScope(content, scopeKey);
            long version = positiveLong(envelope, "snapshotVersion");
            long contentVersion = positiveLong(content, "snapshotVersion");
            if (version != contentVersion) {
                throw new IllegalArgumentException("runtime snapshot version mismatch");
            }
            String failPolicy = text(content, "failPolicy", "FAIL_CLOSED").toUpperCase();
            if (!Set.of("FAIL_OPEN", "FAIL_CLOSED", "STATIC_ACTION").contains(failPolicy)) {
                throw new IllegalArgumentException("runtime fail policy is invalid");
            }
            String staticAction =
                    text(content, "staticFailAction", "REVIEW").toUpperCase(Locale.ROOT);
            if (!ACTIONS.contains(staticAction)) {
                throw new IllegalArgumentException("runtime static fail action is invalid");
            }
            List<StreamingRuleSpec> rules = rules(content.path("rules"));
            StreamingRuntimeSnapshot snapshot =
                    new StreamingRuntimeSnapshot(
                            scopeKey,
                            safeToken(envelope, "releaseId"),
                            safeToken(envelope, "snapshotId"),
                            version,
                            failPolicy,
                            staticAction,
                            rules);
            boolean rollback =
                    "CONFIG_ROLLBACK_REQUESTED".equals(eventType)
                            || "ROLLBACK".equalsIgnoreCase(text(envelope, "releaseType", "FULL"));
            return new DecodedRuntimeCommand(eventType, snapshot, command.eventKey(), rollback);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalArgumentException("runtime command is invalid", failure);
        }
    }

    public RuntimeCommandIdentity identity(RuntimeCommand command) {
        try {
            JsonNode envelope = objectMapper.readTree(command.payloadJson());
            JsonNode scope = envelope.path("scope");
            RuntimeScopeKey scopeKey =
                    new RuntimeScopeKey(
                            required(scope, "tenantId"),
                            required(scope, "workspaceId"),
                            required(scope, "appId"),
                            required(scope, "environmentId"));
            String eventType = required(command.eventType(), "eventType").toUpperCase(Locale.ROOT);
            String stage =
                    Set.of("CONFIG_ACTIVATE_REQUESTED", "CONFIG_ROLLBACK_REQUESTED")
                                    .contains(eventType)
                            ? "ACTIVE"
                            : "READY";
            return new RuntimeCommandIdentity(
                    scopeKey,
                    safeToken(envelope, "releaseId"),
                    positiveLong(envelope, "snapshotVersion"),
                    stage);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalArgumentException("runtime command identity is invalid", failure);
        }
    }

    private List<StreamingRuleSpec> rules(JsonNode node) {
        if (!node.isArray() || node.isEmpty()) {
            throw new IllegalArgumentException("runtime snapshot has no rules");
        }
        List<StreamingRuleSpec> result = new ArrayList<>();
        for (JsonNode rule : node) {
            String ruleId = required(rule, "ruleId");
            String expression = required(rule, "dslText");
            compiler.compile(ruleId, expression);
            String action = text(rule, "actionRecommendation", "REVIEW").toUpperCase(Locale.ROOT);
            if (!ACTIONS.contains(action)) {
                throw new IllegalArgumentException("runtime rule action is invalid: " + ruleId);
            }
            int weight = bounded(rule.path("riskScoreWeight").asInt(1), 1, 100, "weight");
            int priority = bounded(rule.path("priority").asInt(100), 1, 10_000, "priority");
            String levelText = text(rule, "riskLevel", levelForAction(action).name());
            RiskLevel riskLevel;
            try {
                riskLevel = RiskLevel.valueOf(levelText.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException failure) {
                throw new IllegalArgumentException(
                        "runtime rule riskLevel is invalid: " + ruleId, failure);
            }
            result.add(
                    new StreamingRuleSpec(
                            ruleId,
                            text(rule, "ruleCode", ruleId),
                            text(rule, "ruleType", "EXPRESSION"),
                            expression,
                            riskLevel,
                            action,
                            priority,
                            weight));
        }
        return List.copyOf(result);
    }

    private static RiskLevel levelForAction(String action) {
        return switch (action) {
            case "ALLOW" -> RiskLevel.LOW;
            case "WARN" -> RiskLevel.MEDIUM;
            case "VERIFY", "REVIEW", "LIMIT" -> RiskLevel.HIGH;
            case "DISABLE", "BLOCK" -> RiskLevel.CRITICAL;
            default -> throw new IllegalArgumentException("unsupported action");
        };
    }

    private static void assertContentScope(JsonNode content, RuntimeScopeKey scope) {
        if (!scope.tenantId().equals(required(content, "tenantId"))
                || !scope.workspaceId().equals(required(content, "workspaceId"))
                || !scope.appId().equals(required(content, "appId"))
                || !scope.environment().equals(required(content, "environmentId"))) {
            throw new IllegalArgumentException("runtime snapshot scope mismatch");
        }
    }

    private static int bounded(int value, int min, int max, String field) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(field + " must be between " + min + " and " + max);
        }
        return value;
    }

    private static long positiveLong(JsonNode node, String field) {
        long value = node.path(field).asLong(0);
        if (value <= 0) throw new IllegalArgumentException(field + " must be positive");
        return value;
    }

    private static String required(JsonNode node, String field) {
        return required(node.path(field).asText(), field);
    }

    private static String safeToken(JsonNode node, String field) {
        String value = required(node, field);
        if (!value.matches("[A-Za-z0-9._:-]{1,128}")) {
            throw new IllegalArgumentException(field + " contains unsupported characters");
        }
        return value;
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }

    private static String text(JsonNode node, String field, String fallback) {
        String value = node.path(field).asText();
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String sha256(String value) throws Exception {
        byte[] digest =
                MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder(digest.length * 2);
        for (byte item : digest) result.append(String.format("%02x", item));
        return result.toString();
    }
}
