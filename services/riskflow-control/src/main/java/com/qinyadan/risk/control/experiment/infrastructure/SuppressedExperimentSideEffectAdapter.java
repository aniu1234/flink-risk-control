package com.qinyadan.risk.control.experiment.infrastructure;

import com.qinyadan.risk.control.experiment.application.ExperimentSideEffectGuard;
import org.springframework.stereotype.Component;

@Component
public final class SuppressedExperimentSideEffectAdapter implements ExperimentSideEffectGuard {
    @Override
    public String mode() {
        return "SUPPRESSED";
    }
}
