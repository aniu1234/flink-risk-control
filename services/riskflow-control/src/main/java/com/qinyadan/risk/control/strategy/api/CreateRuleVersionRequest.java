package com.qinyadan.risk.control.strategy.api;

public record CreateRuleVersionRequest(String sourceVersionId, String dslLanguage,
                                       String dslText, String actionJson,
                                       String featureRefsJson, String inputValidationSchema,
                                       String publishForApprovalReason) {
}
