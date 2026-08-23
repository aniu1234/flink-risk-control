package com.qinyadan.risk.contracts.experiment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class EvaluationFactContractTest {
    @Test
    void acceptsSideEffectFreeEvaluation() {
        assertDoesNotThrow(() -> fact("SUPPRESSED"));
    }

    @Test
    void rejectsEvaluationThatCanProduceSideEffects() {
        assertThrows(IllegalArgumentException.class, () -> fact("ENABLED"));
    }

    private static EvaluationFact fact(String sideEffectMode) {
        return new EvaluationFact(
                "evf_1",
                "xrun_1",
                "eds_1",
                "tenant-1",
                "workspace-1",
                "app-1",
                "environment-1",
                "sample-1",
                "rule-version-1",
                "rule-1",
                "OK",
                true,
                "HIGH",
                80,
                "REVIEW",
                100,
                "checksum",
                "{}",
                sideEffectMode,
                1L);
    }
}
