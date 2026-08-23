package com.qinyadan.risk.online.runtime;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.config.distributor.RuntimeCommandHandler;
import com.qinyadan.risk.contracts.release.RuntimeAck;
import com.qinyadan.risk.contracts.release.RuntimeCommand;
import com.qinyadan.risk.online.quota.domain.QuotaPolicy;
import com.qinyadan.risk.online.runtime.RuntimeSnapshotStore.RuntimeRuleSpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RuntimeSnapshotCommandHandler implements RuntimeCommandHandler {
    private final ObjectMapper objectMapper;
    private final RuntimeSnapshotStore snapshotStore;
    private final String runtimeType;
    private final String instanceId;

    public RuntimeSnapshotCommandHandler(
            ObjectMapper objectMapper,
            RuntimeSnapshotStore snapshotStore,
            @Value("${riskflow.runtime-consumer.runtime-type:ONLINE}") String runtimeType,
            @Value("${riskflow.runtime-consumer.instance-id:online-local}") String instanceId) {
        this.objectMapper = objectMapper;
        this.snapshotStore = snapshotStore;
        this.runtimeType = runtimeType;
        this.instanceId = instanceId;
    }

    @Override
    public RuntimeAck handle(RuntimeCommand command) throws Exception {
        JsonNode envelope = objectMapper.readTree(command.payloadJson());
        String releaseId = required(envelope, "releaseId");
        JsonNode scope = envelope.path("scope");
        String tenantId = required(scope, "tenantId");
        String workspaceId = required(scope, "workspaceId");
        String appId = required(scope, "appId");
        String environmentId = required(scope, "environmentId");
        String version = required(envelope, "snapshotVersion");
        boolean rollback =
                "CONFIG_ROLLBACK_REQUESTED".equals(command.eventType())
                        || "ROLLBACK".equalsIgnoreCase(text(envelope, "releaseType", "FULL"));
        boolean activate =
                "CONFIG_ACTIVATE_REQUESTED".equals(command.eventType())
                        || "CONFIG_ROLLBACK_REQUESTED".equals(command.eventType());
        String stage = activate ? "ACTIVE" : "READY";
        try {
            String contentJson = required(envelope, "contentJson");
            if (!required(envelope, "contentSha256").equals(sha256(contentJson))) {
                throw new IllegalArgumentException("runtime snapshot checksum mismatch");
            }
            JsonNode content = objectMapper.readTree(contentJson);
            List<RuntimeRuleSpec> specs = readRules(content.path("rules"));
            QuotaPolicy quotaPolicy = readQuotaPolicy(content.path("quotaPolicy"));
            snapshotStore.prepare(
                    tenantId,
                    workspaceId,
                    appId,
                    environmentId,
                    version,
                    text(content, "failPolicy", "FAIL_CLOSED"),
                    text(content, "staticFailAction", "REVIEW"),
                    content.path("decisionTimeoutMs").asInt(3000),
                    quotaPolicy,
                    specs,
                    rollback);
            if (activate)
                snapshotStore.activate(tenantId, workspaceId, appId, environmentId, version);
            return new RuntimeAck(
                    releaseId,
                    tenantId,
                    workspaceId,
                    appId,
                    environmentId,
                    runtimeType,
                    instanceId,
                    stage,
                    stage,
                    version,
                    activate ? "runtime snapshot activated" : "runtime snapshot prepared");
        } catch (Exception failure) {
            return new RuntimeAck(
                    releaseId,
                    tenantId,
                    workspaceId,
                    appId,
                    environmentId,
                    runtimeType,
                    instanceId,
                    stage,
                    "FAILED",
                    version,
                    failure.getMessage());
        }
    }

    private static List<RuntimeRuleSpec> readRules(JsonNode rulesNode) {
        if (!rulesNode.isArray() || rulesNode.isEmpty())
            throw new IllegalArgumentException("runtime snapshot has no rules");
        List<RuntimeRuleSpec> result = new ArrayList<>();
        for (JsonNode rule : rulesNode) {
            result.add(
                    new RuntimeRuleSpec(
                            required(rule, "ruleId"),
                            required(rule, "dslText"),
                            text(rule, "riskLevel", "LOW"),
                            text(rule, "actionRecommendation", "REVIEW"),
                            rule.path("riskScoreWeight").asInt(1),
                            readFeatureRefs(rule.path("featureRefs"))));
        }
        return result;
    }

    private static List<String> readFeatureRefs(JsonNode node) {
        if (!node.isArray()) return List.of();
        List<String> refs = new ArrayList<>();
        node.forEach(
                item -> {
                    String value = item.asText();
                    if (value != null && !value.isBlank()) refs.add(value);
                });
        return List.copyOf(refs);
    }

    private static QuotaPolicy readQuotaPolicy(JsonNode node) {
        if (!node.isObject()) return QuotaPolicy.unlimited();
        return new QuotaPolicy(
                text(node, "metricCode", "decision.sync.request"),
                text(node, "period", "MONTH"),
                text(node, "limitType", "UNLIMITED"),
                nullableLong(node, "softLimit"),
                nullableLong(node, "hardLimit"),
                node.path("failOpen").asBoolean(true));
    }

    private static Long nullableLong(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asLong();
    }

    private static String required(JsonNode node, String field) {
        String value = node.path(field).asText();
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " must not be blank");
        return value;
    }

    private static String text(JsonNode node, String field, String fallback) {
        String value = node.path(field).asText();
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String sha256(String value) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte item : digest) result.append(String.format("%02x", item));
            return result.toString();
        } catch (Exception failure) {
            throw new IllegalStateException("SHA-256 is unavailable", failure);
        }
    }
}
