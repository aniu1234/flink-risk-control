package com.qinyadan.risk.control.experiment.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class ExperimentRunStateMachine {
    private static final Map<ExperimentRunStatus, Set<ExperimentRunStatus>> TRANSITIONS =
            transitions();

    private ExperimentRunStateMachine() {}

    public static ExperimentRunStatus transition(
            ExperimentRunStatus current, ExperimentRunStatus target) {
        if (current == null || target == null) {
            throw new IllegalArgumentException("experiment run status must not be null");
        }
        if (!TRANSITIONS.getOrDefault(current, Set.of()).contains(target)) {
            throw new IllegalStateException(
                    "experiment run cannot transition from " + current + " to " + target);
        }
        return target;
    }

    private static Map<ExperimentRunStatus, Set<ExperimentRunStatus>> transitions() {
        Map<ExperimentRunStatus, Set<ExperimentRunStatus>> value =
                new EnumMap<>(ExperimentRunStatus.class);
        value.put(
                ExperimentRunStatus.CREATED,
                EnumSet.of(
                        ExperimentRunStatus.QUEUED,
                        ExperimentRunStatus.RUNNING,
                        ExperimentRunStatus.CANCELLED));
        value.put(
                ExperimentRunStatus.QUEUED,
                EnumSet.of(ExperimentRunStatus.RUNNING, ExperimentRunStatus.CANCELLED));
        value.put(
                ExperimentRunStatus.RUNNING,
                EnumSet.of(
                        ExperimentRunStatus.SUCCEEDED,
                        ExperimentRunStatus.PARTIAL,
                        ExperimentRunStatus.FAILED,
                        ExperimentRunStatus.CANCELLED));
        return Map.copyOf(value);
    }
}
