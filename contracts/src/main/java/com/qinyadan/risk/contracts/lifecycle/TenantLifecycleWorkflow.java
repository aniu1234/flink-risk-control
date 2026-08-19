package com.qinyadan.risk.contracts.lifecycle;

import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

@WorkflowInterface
public interface TenantLifecycleWorkflow {
    @WorkflowMethod
    void execute(TenantLifecycleCommand command);
}
