package com.qinyadan.risk.control.riskops.domain;

import java.util.Map;
import java.util.Set;

public final class RiskCaseStatusMachine {
    private static final Map<String, Set<String>> TRANSITIONS =
            Map.of(
                    "OPEN", Set.of("ASSIGNED", "IN_REVIEW", "CLOSED"),
                    "ASSIGNED", Set.of("IN_REVIEW", "SUSPENDED", "CLOSED"),
                    "IN_REVIEW", Set.of("ASSIGNED", "SUSPENDED", "CLOSED"),
                    "SUSPENDED", Set.of("ASSIGNED", "IN_REVIEW", "CLOSED"),
                    "CLOSED", Set.of());

    private RiskCaseStatusMachine() {}

    public static void requireTransition(
            String fromStatus,
            String toStatus,
            String assignedTo,
            String finalDecision,
            String reason) {
        if (fromStatus == null || !TRANSITIONS.containsKey(fromStatus)) {
            throw new IllegalArgumentException("current case status is invalid");
        }
        if (toStatus == null || !TRANSITIONS.get(fromStatus).contains(toStatus)) {
            throw new IllegalStateException(
                    "case cannot transition from " + fromStatus + " to " + toStatus);
        }
        if ("ASSIGNED".equals(toStatus) && blank(assignedTo)) {
            throw new IllegalArgumentException("assignedTo is required when assigning a case");
        }
        if ("CLOSED".equals(toStatus) && (blank(finalDecision) || blank(reason))) {
            throw new IllegalArgumentException(
                    "finalDecision and reason are required when closing a case");
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
