package com.qinyadan.risk.kernel.compiler;

import com.googlecode.aviator.AviatorEvaluator;
import com.qinyadan.risk.contracts.error.ErrorCode;

/** Aviator compatibility compiler behind the replaceable RuleCompiler boundary. */
public final class AviatorRuleCompiler implements RuleCompiler {
    @Override
    public CompiledRule compile(String ruleId, String expression) {
        if (ruleId == null || ruleId.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    ErrorCode.RULE_COMPILATION_FAILED.name() + ": ruleId is blank");
        }
        if (expression == null || expression.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    ErrorCode.RULE_COMPILATION_FAILED.name() + ": expression is blank");
        }
        try {
            return new CompiledRule(ruleId, expression, AviatorEvaluator.compile(expression));
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(
                    ErrorCode.RULE_COMPILATION_FAILED.name() + ": " + ruleId, ex);
        }
    }
}
