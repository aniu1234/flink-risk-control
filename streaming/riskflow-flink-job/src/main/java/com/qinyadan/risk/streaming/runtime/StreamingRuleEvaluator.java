package com.qinyadan.risk.streaming.runtime;

import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.contracts.decision.RiskLevel;
import com.qinyadan.risk.kernel.compiler.AviatorRuleCompiler;
import com.qinyadan.risk.kernel.compiler.CompiledRule;
import com.qinyadan.risk.streaming.cep.PatternMatchResult;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Deterministic evaluator for one immutable streaming snapshot. */
public final class StreamingRuleEvaluator {
    private final StreamingRuntimeSnapshot snapshot;
    private final List<CompiledStreamingRule> rules;

    public StreamingRuleEvaluator(StreamingRuntimeSnapshot snapshot) {
        this.snapshot = snapshot;
        AviatorRuleCompiler compiler = new AviatorRuleCompiler();
        this.rules =
                snapshot.rules().stream()
                        .map(
                                rule ->
                                        new CompiledStreamingRule(
                                                rule,
                                                compiler.compile(rule.ruleId(), rule.expression())))
                        .toList();
    }

    public DecisionFact evaluate(PatternMatchResult match) {
        long started = System.nanoTime();
        Map<String, Object> context = new LinkedHashMap<>(match.getContext());
        context.put("patternType", match.getPatternType());
        context.put("eventType", match.getEventType());
        context.put("subjectType", match.getSubjectType());
        List<StreamingRuleSpec> matched = new ArrayList<>();
        List<String> failures = new ArrayList<>();
        for (CompiledStreamingRule rule : rules) {
            try {
                if (rule.compiled().matches(context)) matched.add(rule.spec());
            } catch (RuntimeException failure) {
                failures.add(rule.spec().ruleId());
            }
        }
        if (!failures.isEmpty()) {
            return fallback(
                    match,
                    snapshot,
                    "RULE_EXECUTION_FAILED",
                    elapsedMillis(started),
                    Map.of("failedRuleIds", List.copyOf(failures)));
        }
        matched.sort(ruleOrder());
        StreamingRuleSpec top = matched.isEmpty() ? null : matched.get(0);
        DecisionFact fact = base(match, snapshot, elapsedMillis(started));
        fact.setRiskLevel(top == null ? RiskLevel.LOW : top.riskLevel());
        fact.setRiskScore(top == null ? 0 : top.riskLevel().getScore());
        fact.setAction(top == null ? "ALLOW" : top.action());
        fact.setMatchedRuleIds(matched.stream().map(StreamingRuleSpec::ruleId).toList());
        Map<String, Object> explanation = new LinkedHashMap<>();
        explanation.put("patternType", match.getPatternType());
        explanation.put("matchedRuleCount", matched.size());
        explanation.put("finalRuleId", top == null ? null : top.ruleId());
        explanation.put("snapshotVersion", Long.toString(snapshot.version()));
        explanation.put("evaluationStatus", top == null ? "NO_RULE_MATCHED" : "MATCHED");
        fact.setExplanation(explanation);
        fact.validatePublished();
        return fact;
    }

    public static DecisionFact unloaded(PatternMatchResult match) {
        return fallback(match, null, "RUNTIME_SNAPSHOT_UNAVAILABLE", 0, Map.of());
    }

    private static DecisionFact fallback(
            PatternMatchResult match,
            StreamingRuntimeSnapshot snapshot,
            String reason,
            long latencyMs,
            Map<String, Object> extra) {
        String failPolicy = snapshot == null ? "FAIL_CLOSED" : snapshot.failPolicy();
        String action =
                switch (failPolicy) {
                    case "FAIL_OPEN" -> "ALLOW";
                    case "STATIC_ACTION" -> snapshot.staticFailAction();
                    default -> "REVIEW";
                };
        RiskLevel level = levelForAction(action);
        DecisionFact fact = base(match, snapshot, latencyMs);
        fact.setRiskLevel(level);
        fact.setRiskScore(level.getScore());
        fact.setAction(action);
        fact.setDegraded(true);
        fact.setFallbackReason(reason);
        Map<String, Object> explanation = new LinkedHashMap<>();
        explanation.put("patternType", match.getPatternType());
        explanation.put("evaluationStatus", "DEGRADED");
        explanation.put("fallbackReason", reason);
        explanation.putAll(extra);
        fact.setExplanation(explanation);
        fact.validatePublished();
        return fact;
    }

    private static DecisionFact base(
            PatternMatchResult match, StreamingRuntimeSnapshot snapshot, long latencyMs) {
        String version = snapshot == null ? "UNLOADED" : Long.toString(snapshot.version());
        String seed =
                String.join(
                        "|",
                        match.getTenantId(),
                        match.getWorkspaceId(),
                        match.getAppId(),
                        match.getEnvironment(),
                        match.getEventId(),
                        match.getPatternType(),
                        version);
        DecisionFact fact = new DecisionFact();
        fact.setDecisionId(stableId("dec_", seed));
        fact.setDecisionRequestId(stableId("req_", seed));
        fact.setRequestId(blank(match.getRequestId()) ? match.getEventId() : match.getRequestId());
        fact.setEventId(match.getEventId());
        fact.setTenantId(match.getTenantId());
        fact.setWorkspaceId(match.getWorkspaceId());
        fact.setAppId(match.getAppId());
        fact.setEnvironment(match.getEnvironment());
        fact.setSubjectId(match.getUserId());
        fact.setReleaseId(snapshot == null ? null : snapshot.releaseId());
        fact.setRuntimeProfileVersion(version);
        fact.setFeatureVersion("streaming-cep-v1");
        fact.setLatencyMs(latencyMs);
        fact.setOccurredAt(match.getOccurredAt());
        fact.setDecidedAt(System.currentTimeMillis());
        return fact;
    }

    private static Comparator<StreamingRuleSpec> ruleOrder() {
        return Comparator.comparingInt((StreamingRuleSpec rule) -> rule.riskLevel().getScore())
                .reversed()
                .thenComparing(Comparator.comparingInt(StreamingRuleSpec::weight).reversed())
                .thenComparingInt(StreamingRuleSpec::priority)
                .thenComparing(StreamingRuleSpec::ruleId);
    }

    private static RiskLevel levelForAction(String action) {
        return switch (action) {
            case "ALLOW" -> RiskLevel.LOW;
            case "WARN" -> RiskLevel.MEDIUM;
            case "VERIFY", "REVIEW", "LIMIT" -> RiskLevel.HIGH;
            case "DISABLE", "BLOCK" -> RiskLevel.CRITICAL;
            default -> RiskLevel.HIGH;
        };
    }

    private static String stableId(String prefix, String seed) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(seed.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte item : digest) hex.append(String.format("%02x", item));
            return prefix + hex.substring(0, 22);
        } catch (Exception failure) {
            throw new IllegalStateException("SHA-256 is unavailable", failure);
        }
    }

    private static long elapsedMillis(long started) {
        return Math.max(0, (System.nanoTime() - started) / 1_000_000L);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private record CompiledStreamingRule(StreamingRuleSpec spec, CompiledRule compiled) {}
}
