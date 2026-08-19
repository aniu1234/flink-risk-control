package com.qinyadan.risk.control.tenant.infrastructure;

import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleCommand;
import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleWorkflow;
import com.qinyadan.risk.control.tenant.domain.TenantLifecycleWorkflowGateway;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowExecutionAlreadyStarted;
import io.temporal.client.WorkflowOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TemporalTenantLifecycleWorkflowGateway implements TenantLifecycleWorkflowGateway {
    private final WorkflowClient workflowClient;
    private final boolean enabled;
    private final String taskQueue;

    public TemporalTenantLifecycleWorkflowGateway(
            WorkflowClient workflowClient,
            @Value("${riskflow.temporal.enabled:false}") boolean enabled,
            @Value("${riskflow.temporal.tenant-lifecycle-task-queue:riskflow-tenant-lifecycle}")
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
    public String start(TenantLifecycleCommand command) {
        String workflowId = "riskflow-tenant-lifecycle-" + command.taskId();
        TenantLifecycleWorkflow workflow =
                workflowClient.newWorkflowStub(
                        TenantLifecycleWorkflow.class,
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
