package com.qinyadan.risk.contracts.runtime;

import com.qinyadan.risk.contracts.decision.RiskLevel;
import java.io.Serial;
import java.io.Serializable;

/** Immutable rule definition contained in a {@link RuntimeProfile}. */
public record RuleDefinition(
        String ruleId,
        String name,
        String expression,
        RiskLevel riskLevel,
        String action,
        int weight,
        boolean enabled)
        implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
}
