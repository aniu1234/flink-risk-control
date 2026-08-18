package com.qinyadan.risk.kernel.compiler;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AviatorRuleCompilerTest {

    private final RuleCompiler compiler = new AviatorRuleCompiler();

    @Test
    void compilesAndEvaluatesAValidExpression() {
        CompiledRule rule = compiler.compile("high_value", "score >= 80");

        assertTrue(rule.matches(Map.of("score", 90)));
        assertFalse(rule.matches(Map.of("score", 20)));
    }

    @Test
    void rejectsAnInvalidExpression() {
        assertThrows(IllegalArgumentException.class,
                () -> compiler.compile("broken", "score >="));
    }
}
