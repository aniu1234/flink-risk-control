package com.qinyadan.risk.contracts.decision;

public record DecisionFactPublishReceipt(String decisionRequestId, String requestId,
                                         String decisionId, boolean duplicate,
                                         boolean compensated, long acceptedAt) {
}
