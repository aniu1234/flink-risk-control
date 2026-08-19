package com.qinyadan.risk.kernel.compiler;

import com.googlecode.aviator.Expression;
import java.util.Map;

/** Compiled rule IR wrapper; the engine implementation remains replaceable. */
public final class CompiledRule {
    private final String ruleId;
    private final String expression;
    private final Expression executable;

    public CompiledRule(String ruleId, String expression, Expression executable) {
        this.ruleId = ruleId;
        this.expression = expression;
        this.executable = executable;
    }

    public boolean matches(Map<String, Object> context) {
        Object result = executable.execute(context);
        return result instanceof Boolean && (Boolean) result;
    }

    public String getRuleId() {
        return ruleId;
    }

    public String getExpression() {
        return expression;
    }
}
