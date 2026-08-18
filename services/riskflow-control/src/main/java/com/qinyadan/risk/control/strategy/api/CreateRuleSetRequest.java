package com.qinyadan.risk.control.strategy.api;

public record CreateRuleSetRequest(String ruleSetCode, String ruleSetName,
                                   String scenario, String purpose, String tagsJson) {
}
