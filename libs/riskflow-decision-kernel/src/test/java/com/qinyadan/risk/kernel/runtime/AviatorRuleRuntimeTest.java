package com.qinyadan.risk.kernel.runtime;

import com.qinyadan.risk.contracts.decision.RiskLevel;
import com.qinyadan.risk.kernel.rule.AviatorRuleEngine;
import com.qinyadan.risk.kernel.rule.RuleConfig;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AviatorRuleRuntimeTest {

    @Test
    void returnsAStableExplanationForMatchedRule() {
        RuleConfig rule = new RuleConfig();
        rule.setId("high_value");
        rule.setName("High value");
        rule.setExpression("score >= 80");
        rule.setRiskLevel(RiskLevel.HIGH);
        rule.setAction("BLOCK");
        rule.setWeight(10);
        rule.setEnabled(true);

        AviatorRuleEngine engine = new AviatorRuleEngine(16, 60);
        engine.registerRule(rule);

        DecisionExplanation explanation = new AviatorRuleRuntime(engine)
                .evaluate(Map.of("score", 95));

        assertEquals(RiskLevel.HIGH, explanation.getRiskLevel());
        assertEquals(80, explanation.getRiskScore());
        assertEquals("BLOCK", explanation.getAction());
        assertEquals(java.util.List.of("high_value"), explanation.getMatchedRuleIds());
    }
}
