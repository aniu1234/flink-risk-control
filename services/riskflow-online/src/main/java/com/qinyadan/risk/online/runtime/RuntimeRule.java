package com.qinyadan.risk.online.runtime;

import com.qinyadan.risk.contracts.decision.RiskLevel;
import com.qinyadan.risk.kernel.compiler.CompiledRule;
import java.util.List;
import lombok.Value;

@Value
public class RuntimeRule {
    String ruleId;
    RiskLevel riskLevel;
    String action;
    int weight;
    List<String> featureRefs;
    CompiledRule compiledRule;
}
