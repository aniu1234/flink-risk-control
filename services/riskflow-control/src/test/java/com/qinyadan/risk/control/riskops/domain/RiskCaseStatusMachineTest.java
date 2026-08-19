package com.qinyadan.risk.control.riskops.domain;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class RiskCaseStatusMachineTest {
    @Test
    void allowsAssignmentAndReviewLifecycle() {
        assertDoesNotThrow(
                () ->
                        RiskCaseStatusMachine.requireTransition(
                                "OPEN", "ASSIGNED", "reviewer-1", null, "triage"));
        assertDoesNotThrow(
                () ->
                        RiskCaseStatusMachine.requireTransition(
                                "ASSIGNED", "IN_REVIEW", null, null, "start review"));
        assertDoesNotThrow(
                () ->
                        RiskCaseStatusMachine.requireTransition(
                                "IN_REVIEW", "CLOSED", null, "TRUE_POSITIVE", "confirmed fraud"));
    }

    @Test
    void rejectsClosingWithoutDecisionAndReason() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        RiskCaseStatusMachine.requireTransition(
                                "IN_REVIEW", "CLOSED", null, null, null));
    }

    @Test
    void closedCaseCannotBeReopened() {
        assertThrows(
                IllegalStateException.class,
                () ->
                        RiskCaseStatusMachine.requireTransition(
                                "CLOSED", "IN_REVIEW", null, null, "reopen"));
    }
}
