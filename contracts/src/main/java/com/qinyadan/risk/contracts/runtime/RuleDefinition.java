package com.qinyadan.risk.contracts.runtime;

import com.qinyadan.risk.contracts.decision.RiskLevel;

import java.io.Serializable;

/** Immutable-at-runtime rule definition contained in a RuntimeProfile. */
public class RuleDefinition implements Serializable {
    private static final long serialVersionUID = 1L;

    private String ruleId;
    private String name;
    private String expression;
    private RiskLevel riskLevel;
    private String action;
    private int weight;
    private boolean enabled;

    public RuleDefinition() {
    }

    public String getRuleId() { return ruleId; }
    public void setRuleId(String ruleId) { this.ruleId = ruleId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getExpression() { return expression; }
    public void setExpression(String expression) { this.expression = expression; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public void setRiskLevel(RiskLevel riskLevel) { this.riskLevel = riskLevel; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public int getWeight() { return weight; }
    public void setWeight(int weight) { this.weight = weight; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
