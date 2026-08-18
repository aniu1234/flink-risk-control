package com.qinyadan.risk.control.strategy.api;

public record CreateRuleRequest(String ruleCode, String ruleName, String ruleCategory,
                                String ruleType, String actionRecommendation,
                                Integer priority, Integer riskScoreWeight,
                                String description, String rationale) {
}
