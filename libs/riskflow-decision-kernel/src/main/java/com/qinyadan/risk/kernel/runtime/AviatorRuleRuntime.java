package com.qinyadan.risk.kernel.runtime;

import com.qinyadan.risk.contracts.decision.RiskLevel;
import com.qinyadan.risk.kernel.rule.AviatorRuleEngine;
import com.qinyadan.risk.kernel.rule.RuleConfig;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Adapter exposing the existing Aviator engine through the stable RuleRuntime contract. */
public final class AviatorRuleRuntime implements RuleRuntime {
    private final AviatorRuleEngine engine;

    public AviatorRuleRuntime(AviatorRuleEngine engine) {
        if (engine == null) {
            throw new IllegalArgumentException("engine must not be null");
        }
        this.engine = engine;
    }

    @Override
    public DecisionExplanation evaluate(Map<String, Object> context) {
        List<RuleConfig> matched =
                engine.executeRules(context == null ? Collections.emptyMap() : context);
        if (matched.isEmpty()) {
            return new DecisionExplanation(RiskLevel.LOW, 0, "ALLOW", Collections.emptyList());
        }

        RuleConfig top =
                matched.stream()
                        .max(
                                (left, right) -> {
                                    int level =
                                            Integer.compare(
                                                    left.getRiskLevel().getScore(),
                                                    right.getRiskLevel().getScore());
                                    return level == 0
                                            ? Integer.compare(left.getWeight(), right.getWeight())
                                            : level;
                                })
                        .orElse(matched.get(0));

        return new DecisionExplanation(
                top.getRiskLevel(),
                top.getRiskLevel().getScore(),
                top.getAction(),
                matched.stream().map(RuleConfig::getId).collect(Collectors.toList()));
    }
}
