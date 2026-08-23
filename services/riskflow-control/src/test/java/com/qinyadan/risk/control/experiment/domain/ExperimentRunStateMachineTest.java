package com.qinyadan.risk.control.experiment.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ExperimentRunStateMachineTest {
    @Test
    void allowsQueuedReplayToComplete() {
        assertEquals(
                ExperimentRunStatus.RUNNING,
                ExperimentRunStateMachine.transition(
                        ExperimentRunStatus.QUEUED, ExperimentRunStatus.RUNNING));
        assertEquals(
                ExperimentRunStatus.SUCCEEDED,
                ExperimentRunStateMachine.transition(
                        ExperimentRunStatus.RUNNING, ExperimentRunStatus.SUCCEEDED));
    }

    @Test
    void rejectsTerminalRunRestart() {
        assertThrows(
                IllegalStateException.class,
                () ->
                        ExperimentRunStateMachine.transition(
                                ExperimentRunStatus.SUCCEEDED, ExperimentRunStatus.RUNNING));
    }
}
