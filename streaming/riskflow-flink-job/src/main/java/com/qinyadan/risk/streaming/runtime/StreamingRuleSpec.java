package com.qinyadan.risk.streaming.runtime;

import com.qinyadan.risk.contracts.decision.RiskLevel;
import java.io.Serial;
import java.io.Serializable;

/** Compiled-at-prepare rule metadata retained in the checkpointed runtime snapshot. */
public record StreamingRuleSpec(
        String ruleId,
        String ruleCode,
        String ruleType,
        String expression,
        RiskLevel riskLevel,
        String action,
        int priority,
        int weight)
        implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
}
