package com.qinyadan.risk.kernel.compiler;

/** Compiles a rule definition without accessing persistence or network resources. */
public interface RuleCompiler {
    CompiledRule compile(String ruleId, String expression);
}
