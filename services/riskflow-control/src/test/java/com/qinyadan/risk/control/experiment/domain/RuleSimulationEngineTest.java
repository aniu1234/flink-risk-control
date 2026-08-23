package com.qinyadan.risk.control.experiment.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qinyadan.risk.control.experiment.domain.RuleSimulationEngine.SimulationRule;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RuleSimulationEngineTest {
    private final RuleSimulationEngine engine = new RuleSimulationEngine();

    @Test
    void selectsHighestRiskMatchedRuleWithoutSideEffects() {
        var result =
                engine.evaluate(
                        List.of(
                                new SimulationRule(
                                        "version-1",
                                        "rule-1",
                                        "amount > 100",
                                        "HIGH",
                                        80,
                                        "REVIEW"),
                                new SimulationRule(
                                        "version-2",
                                        "rule-2",
                                        "amount > 1000",
                                        "CRITICAL",
                                        100,
                                        "BLOCK")),
                        Map.of("amount", 1500));

        assertEquals("BLOCK", result.action());
        assertEquals("CRITICAL", result.riskLevel());
        assertEquals(2, result.outcomes().size());
        assertFalse(result.hasErrors());
    }

    @Test
    void marksInvalidExpressionAsPartialAndReview() {
        var result =
                engine.evaluate(
                        List.of(
                                new SimulationRule(
                                        "version-1", "rule-1", "amount >>>", "HIGH", 80, "BLOCK")),
                        Map.of("amount", 1500));

        assertEquals("REVIEW", result.action());
        assertTrue(result.hasErrors());
        assertEquals("ERROR", result.outcomes().get(0).status());
    }
}
