package com.qinyadan.risk.control.experiment.application;

/** Application port preventing experiment execution from reaching production side effects. */
public interface ExperimentSideEffectGuard {
    String mode();

    default void requireSuppressed() {
        if (!"SUPPRESSED".equals(mode())) {
            throw new IllegalStateException("experiment side effects must be suppressed");
        }
    }
}
