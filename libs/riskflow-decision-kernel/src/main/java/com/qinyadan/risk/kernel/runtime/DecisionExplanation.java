package com.qinyadan.risk.kernel.runtime;

import com.qinyadan.risk.contracts.decision.RiskLevel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Deterministic, serializable explanation produced by a rule runtime. */
public final class DecisionExplanation {
    private final RiskLevel riskLevel;
    private final int riskScore;
    private final String action;
    private final List<String> matchedRuleIds;

    public DecisionExplanation(
            RiskLevel riskLevel, int riskScore, String action, List<String> matchedRuleIds) {
        this.riskLevel = riskLevel;
        this.riskScore = riskScore;
        this.action = action;
        this.matchedRuleIds =
                matchedRuleIds == null
                        ? Collections.emptyList()
                        : Collections.unmodifiableList(new ArrayList<>(matchedRuleIds));
    }

    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    public int getRiskScore() {
        return riskScore;
    }

    public String getAction() {
        return action;
    }

    public List<String> getMatchedRuleIds() {
        return matchedRuleIds;
    }
}
