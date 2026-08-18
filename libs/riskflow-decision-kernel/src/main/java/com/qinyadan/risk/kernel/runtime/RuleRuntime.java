package com.qinyadan.risk.kernel.runtime;

import java.util.Map;

/** Executes a compiled rule set without external side effects. */
public interface RuleRuntime {
    DecisionExplanation evaluate(Map<String, Object> context);
}
