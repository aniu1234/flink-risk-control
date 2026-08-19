package com.qinyadan.risk.worker.lifecycle;

import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleActivities;
import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleCommand;
import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleWorkflow;
import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;
import io.temporal.failure.ApplicationFailure;
import io.temporal.workflow.Workflow;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TenantLifecycleWorkflowImpl implements TenantLifecycleWorkflow {
    private final TenantLifecycleActivities activities = stub(5, Duration.ofSeconds(2));
    private final TenantLifecycleActivities compensationActivities = stub(3, Duration.ofSeconds(1));

    @Override
    public void execute(TenantLifecycleCommand command) {
        List<String> completed = new ArrayList<>();
        try {
            for (String step : steps(command.operation())) {
                activities.execute(command, step);
                completed.add(step);
            }
        } catch (RuntimeException failure) {
            String reason = safeReason(failure);
            Collections.reverse(completed);
            for (String step : completed) {
                try {
                    compensationActivities.compensate(command, step, reason);
                } catch (RuntimeException ignored) {
                    // Keep compensating remaining steps; Temporal history retains each failure.
                }
            }
            try {
                compensationActivities.fail(command, reason);
            } catch (RuntimeException ignored) {
                // The workflow failure remains visible even when the status callback is
                // unavailable.
            }
            throw ApplicationFailure.newFailure(
                    "tenant lifecycle Saga failed", "TENANT_LIFECYCLE_FAILED");
        }
    }

    private static List<String> steps(String operation) {
        if ("RESUME".equals(operation)) {
            return List.of("RESTORE_CREDENTIALS", "RESTORE_ENVIRONMENTS", "COMMIT_TENANT_STATUS");
        }
        if ("PAUSE".equals(operation) || "SUSPEND".equals(operation)) {
            return List.of("FREEZE_ENVIRONMENTS", "SUSPEND_CREDENTIALS", "COMMIT_TENANT_STATUS");
        }
        throw ApplicationFailure.newNonRetryableFailure(
                "unsupported lifecycle operation", "INVALID_OPERATION");
    }

    private static TenantLifecycleActivities stub(int attempts, Duration initialInterval) {
        RetryOptions retry =
                RetryOptions.newBuilder()
                        .setInitialInterval(initialInterval)
                        .setBackoffCoefficient(2.0)
                        .setMaximumInterval(Duration.ofSeconds(30))
                        .setMaximumAttempts(attempts)
                        .build();
        return Workflow.newActivityStub(
                TenantLifecycleActivities.class,
                ActivityOptions.newBuilder()
                        .setStartToCloseTimeout(Duration.ofSeconds(15))
                        .setRetryOptions(retry)
                        .build());
    }

    private static String safeReason(RuntimeException failure) {
        String message = failure.getMessage();
        if (message == null || message.isBlank()) return failure.getClass().getSimpleName();
        return message.length() <= 255 ? message : message.substring(0, 255);
    }
}
