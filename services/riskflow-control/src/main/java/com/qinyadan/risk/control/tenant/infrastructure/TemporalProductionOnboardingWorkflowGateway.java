package com.qinyadan.risk.control.tenant.infrastructure;

import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingCommand;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingWorkflow;
import com.qinyadan.risk.control.tenant.domain.ProductionOnboardingWorkflowGateway;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowExecutionAlreadyStarted;
import io.temporal.client.WorkflowOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TemporalProductionOnboardingWorkflowGateway
        implements ProductionOnboardingWorkflowGateway {
    private final WorkflowClient workflowClient;
    private final boolean enabled;
    private final String taskQueue;

    public TemporalProductionOnboardingWorkflowGateway(
            WorkflowClient workflowClient,
            @Value("${riskflow.temporal.enabled:false}") boolean enabled,
            @Value(
                            "${riskflow.temporal.production-onboarding-task-queue:riskflow-production-onboarding}")
                    String taskQueue) {
        this.workflowClient = workflowClient;
        this.enabled = enabled;
        this.taskQueue = taskQueue;
    }

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public String start(ProductionOnboardingCommand command) {
        String workflowId = "riskflow-production-onboarding-" + command.taskId();
        ProductionOnboardingWorkflow workflow =
                workflowClient.newWorkflowStub(
                        ProductionOnboardingWorkflow.class,
                        WorkflowOptions.newBuilder()
                                .setWorkflowId(workflowId)
                                .setTaskQueue(taskQueue)
                                .build());
        try {
            WorkflowClient.start(workflow::execute, command);
        } catch (WorkflowExecutionAlreadyStarted ignored) {
            // Stable workflow IDs make durable dispatcher retries idempotent.
        }
        return workflowId;
    }
}
