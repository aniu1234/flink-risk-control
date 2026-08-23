package com.qinyadan.risk.control.experiment.domain;

import com.qinyadan.risk.kernel.compiler.AviatorRuleCompiler;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pure rule evaluation used by experiments. It owns no middleware or business side-effect port. */
public final class RuleSimulationEngine {
    private static final Set<String> ACTIONS =
            Set.of("ALLOW", "WARN", "VERIFY", "REVIEW", "LIMIT", "DISABLE", "BLOCK");
    private static final Set<String> RISK_LEVELS = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private final AviatorRuleCompiler compiler = new AviatorRuleCompiler();

    public SimulationResult evaluate(List<SimulationRule> rules, Map<String, Object> input) {
        if (rules == null || rules.isEmpty()) {
            throw new IllegalArgumentException("at least one rule version is required");
        }
        Map<String, Object> safeInput = input == null ? Map.of() : Map.copyOf(input);
        List<SimulationOutcome> outcomes = new ArrayList<>();
        for (SimulationRule rule : rules) {
            validate(rule);
            long startedAt = System.nanoTime();
            try {
                boolean matched =
                        compiler.compile(rule.ruleId(), rule.expression()).matches(safeInput);
                outcomes.add(
                        new SimulationOutcome(
                                rule.ruleVersionId(),
                                rule.ruleId(),
                                "OK",
                                matched,
                                rule.riskLevel(),
                                rule.riskScore(),
                                matched ? rule.action() : "ALLOW",
                                elapsedMicros(startedAt),
                                null));
            } catch (RuntimeException exception) {
                outcomes.add(
                        new SimulationOutcome(
                                rule.ruleVersionId(),
                                rule.ruleId(),
                                "ERROR",
                                false,
                                "MEDIUM",
                                50,
                                "REVIEW",
                                elapsedMicros(startedAt),
                                "RULE_EVALUATION_FAILED"));
            }
        }

        List<SimulationOutcome> matched =
                outcomes.stream()
                        .filter(value -> value.matched() && "OK".equals(value.status()))
                        .toList();
        boolean hasErrors = outcomes.stream().anyMatch(value -> "ERROR".equals(value.status()));
        if (matched.isEmpty()) {
            return new SimulationResult(
                    hasErrors ? "MEDIUM" : "LOW",
                    hasErrors ? 50 : 0,
                    hasErrors ? "REVIEW" : "ALLOW",
                    outcomes,
                    hasErrors);
        }

        SimulationOutcome top =
                matched.stream()
                        .max(
                                Comparator.comparingInt(
                                                (SimulationOutcome value) ->
                                                        riskRank(value.riskLevel()))
                                        .thenComparingInt(value -> actionRank(value.action()))
                                        .thenComparingInt(SimulationOutcome::riskScore))
                        .orElseThrow();
        return new SimulationResult(
                top.riskLevel(), top.riskScore(), top.action(), outcomes, hasErrors);
    }

    private static void validate(SimulationRule rule) {
        if (rule == null
                || blank(rule.ruleVersionId())
                || blank(rule.ruleId())
                || blank(rule.expression())) {
            throw new IllegalArgumentException("simulation rule is incomplete");
        }
        if (!ACTIONS.contains(rule.action()) || !RISK_LEVELS.contains(rule.riskLevel())) {
            throw new IllegalArgumentException("simulation rule action or risk level is invalid");
        }
        if (rule.riskScore() < 0 || rule.riskScore() > 100) {
            throw new IllegalArgumentException("simulation rule risk score is invalid");
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static long elapsedMicros(long startedAt) {
        return Math.max(0, (System.nanoTime() - startedAt) / 1_000L);
    }

    private static int riskRank(String riskLevel) {
        return switch (riskLevel) {
            case "CRITICAL" -> 4;
            case "HIGH" -> 3;
            case "MEDIUM" -> 2;
            default -> 1;
        };
    }

    private static int actionRank(String action) {
        return switch (action) {
            case "BLOCK" -> 7;
            case "DISABLE" -> 6;
            case "LIMIT" -> 5;
            case "REVIEW" -> 4;
            case "VERIFY" -> 3;
            case "WARN" -> 2;
            default -> 1;
        };
    }

    public record SimulationRule(
            String ruleVersionId,
            String ruleId,
            String expression,
            String riskLevel,
            int riskScore,
            String action) {}

    public record SimulationOutcome(
            String ruleVersionId,
            String ruleId,
            String status,
            boolean matched,
            String riskLevel,
            int riskScore,
            String action,
            long durationMicros,
            String errorCode) {}

    public record SimulationResult(
            String riskLevel,
            int riskScore,
            String action,
            List<SimulationOutcome> outcomes,
            boolean hasErrors) {}
}
