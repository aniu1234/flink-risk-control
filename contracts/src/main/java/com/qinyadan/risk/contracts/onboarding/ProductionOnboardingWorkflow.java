package com.qinyadan.risk.contracts.onboarding;

import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

@WorkflowInterface
public interface ProductionOnboardingWorkflow {
    @WorkflowMethod
    void execute(ProductionOnboardingCommand command);
}
