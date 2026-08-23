package com.qinyadan.risk.online.runtime;

import com.qinyadan.risk.contracts.decision.RiskLevel;
import com.qinyadan.risk.kernel.compiler.AviatorRuleCompiler;
import com.qinyadan.risk.kernel.compiler.CompiledRule;
import com.qinyadan.risk.online.quota.domain.QuotaPolicy;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Component;

/** Tenant-scoped two-phase runtime snapshot registry. */
@Component
public class RuntimeSnapshotStore {
    private final ConcurrentMap<ScopeKey, RuntimeSlot> slots = new ConcurrentHashMap<>();
    private final AviatorRuleCompiler compiler = new AviatorRuleCompiler();

    public void prepare(
            String tenantId,
            String workspaceId,
            String appId,
            String environment,
            String runtimeProfileVersion,
            List<RuntimeRuleSpec> specs) {
        prepare(
                tenantId,
                workspaceId,
                appId,
                environment,
                runtimeProfileVersion,
                "FAIL_CLOSED",
                "REVIEW",
                3000,
                QuotaPolicy.unlimited(),
                specs);
    }

    public void prepare(
            String tenantId,
            String workspaceId,
            String appId,
            String environment,
            String runtimeProfileVersion,
            String failPolicy,
            String staticFailAction,
            int decisionTimeoutMs,
            List<RuntimeRuleSpec> specs) {
        prepare(
                tenantId,
                workspaceId,
                appId,
                environment,
                runtimeProfileVersion,
                failPolicy,
                staticFailAction,
                decisionTimeoutMs,
                QuotaPolicy.unlimited(),
                specs);
    }

    public void prepare(
            String tenantId,
            String workspaceId,
            String appId,
            String environment,
            String runtimeProfileVersion,
            String failPolicy,
            String staticFailAction,
            int decisionTimeoutMs,
            QuotaPolicy quotaPolicy,
            List<RuntimeRuleSpec> specs) {
        prepare(
                tenantId,
                workspaceId,
                appId,
                environment,
                runtimeProfileVersion,
                failPolicy,
                staticFailAction,
                decisionTimeoutMs,
                quotaPolicy,
                specs,
                false);
    }

    public void prepare(
            String tenantId,
            String workspaceId,
            String appId,
            String environment,
            String runtimeProfileVersion,
            String failPolicy,
            String staticFailAction,
            int decisionTimeoutMs,
            QuotaPolicy quotaPolicy,
            List<RuntimeRuleSpec> specs,
            boolean rollback) {
        if (specs == null || specs.isEmpty())
            throw new IllegalArgumentException("runtime snapshot has no rules");
        String normalizedPolicy =
                failPolicy == null ? "FAIL_CLOSED" : failPolicy.trim().toUpperCase();
        if (!Set.of("FAIL_OPEN", "FAIL_CLOSED", "STATIC_ACTION").contains(normalizedPolicy)) {
            throw new IllegalArgumentException("runtime fail policy is invalid");
        }
        String normalizedAction =
                staticFailAction == null ? "REVIEW" : staticFailAction.trim().toUpperCase();
        if (!Set.of("ALLOW", "WARN", "VERIFY", "REVIEW", "LIMIT", "DISABLE", "BLOCK")
                .contains(normalizedAction)) {
            throw new IllegalArgumentException("runtime static fail action is invalid");
        }
        if (decisionTimeoutMs <= 0 || decisionTimeoutMs > 30000) {
            throw new IllegalArgumentException(
                    "runtime decision timeout must be between 1 and 30000 milliseconds");
        }
        ScopeKey scope = new ScopeKey(tenantId, workspaceId, appId, environment);
        RuntimeSlot slot = slots.computeIfAbsent(scope, ignored -> new RuntimeSlot());
        synchronized (slot) {
            long incomingVersion = versionOf(runtimeProfileVersion);
            if (!rollback
                    && slot.active != null
                    && versionOf(slot.active.getRuntimeProfileVersion()) >= incomingVersion) return;
            if (!rollback
                    && slot.prepared != null
                    && versionOf(slot.prepared.getRuntimeProfileVersion()) >= incomingVersion)
                return;
            List<RuntimeRule> rules =
                    specs.stream()
                            .map(
                                    spec -> {
                                        CompiledRule compiled =
                                                compiler.compile(spec.ruleId(), spec.expression());
                                        return new RuntimeRule(
                                                spec.ruleId(),
                                                RiskLevel.valueOf(spec.riskLevel()),
                                                spec.action(),
                                                spec.weight(),
                                                List.copyOf(spec.featureRefs()),
                                                compiled);
                                    })
                            .toList();
            slot.prepared =
                    new RuntimeSnapshot(
                            tenantId,
                            workspaceId,
                            appId,
                            environment,
                            runtimeProfileVersion,
                            normalizedPolicy,
                            normalizedAction,
                            decisionTimeoutMs,
                            quotaPolicy == null ? QuotaPolicy.unlimited() : quotaPolicy,
                            List.copyOf(rules));
        }
    }

    public void activate(
            String tenantId,
            String workspaceId,
            String appId,
            String environment,
            String runtimeProfileVersion) {
        RuntimeSlot slot = slots.get(new ScopeKey(tenantId, workspaceId, appId, environment));
        if (slot == null) throw new IllegalStateException("runtime snapshot was not prepared");
        synchronized (slot) {
            if (slot.active != null
                    && slot.active.getRuntimeProfileVersion().equals(runtimeProfileVersion)) return;
            if (slot.prepared == null
                    || !slot.prepared.getRuntimeProfileVersion().equals(runtimeProfileVersion)) {
                throw new IllegalStateException(
                        "prepared runtime snapshot version does not match activate command");
            }
            slot.active = slot.prepared;
            slot.prepared = null;
        }
    }

    public RuntimeSnapshot require(
            String tenantId,
            String workspaceId,
            String appId,
            String environment,
            String runtimeProfileVersion) {
        RuntimeSlot slot = slots.get(new ScopeKey(tenantId, workspaceId, appId, environment));
        RuntimeSnapshot snapshot = slot == null ? null : slot.active;
        if (snapshot == null
                || !snapshot.getRuntimeProfileVersion().equals(runtimeProfileVersion)) {
            throw new IllegalStateException("requested runtime snapshot is not active");
        }
        return snapshot;
    }

    private static long versionOf(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private record ScopeKey(
            String tenantId, String workspaceId, String appId, String environment) {}

    private static final class RuntimeSlot {
        private volatile RuntimeSnapshot prepared;
        private volatile RuntimeSnapshot active;
    }

    public record RuntimeRuleSpec(
            String ruleId,
            String expression,
            String riskLevel,
            String action,
            int weight,
            List<String> featureRefs) {
        public RuntimeRuleSpec {
            featureRefs = featureRefs == null ? List.of() : List.copyOf(featureRefs);
        }

        public RuntimeRuleSpec(
                String ruleId, String expression, String riskLevel, String action, int weight) {
            this(ruleId, expression, riskLevel, action, weight, List.of());
        }
    }
}
