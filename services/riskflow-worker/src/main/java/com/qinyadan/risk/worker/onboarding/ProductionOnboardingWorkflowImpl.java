package com.qinyadan.risk.worker.onboarding;

import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingActivities;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingCommand;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingWorkflow;
import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;
import io.temporal.failure.ApplicationFailure;
import io.temporal.workflow.Workflow;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ProductionOnboardingWorkflowImpl implements ProductionOnboardingWorkflow {
    private static final List<String> STEPS =
            List.of(
                    "RESOURCE_ROUTING",
                    "RUNTIME_PROFILE",
                    "INITIAL_RELEASE",
                    "RUNTIME_ACK",
                    "OPEN_TRAFFIC");

    private final ProductionOnboardingActivities activities = stub(5, Duration.ofSeconds(2));
    private final ProductionOnboardingActivities ackActivities = stub(120, Duration.ofSeconds(5));
    private final ProductionOnboardingActivities compensationActivities =
            stub(3, Duration.ofSeconds(1));

    @Override
    public void execute(ProductionOnboardingCommand command) {
        List<String> completed = new ArrayList<>();
        try {
            for (String step : STEPS) {
                if ("RUNTIME_ACK".equals(step)) {
                    ackActivities.execute(command, step);
                } else {
                    activities.execute(command, step);
                }
                completed.add(step);
            }
        } catch (RuntimeException failure) {
            String reason = safeReason(failure);
            Collections.reverse(completed);
            for (String step : completed) {
                try {
                    compensationActivities.compensate(command, step, reason);
                } catch (RuntimeException ignored) {
                    // Continue the compensation chain; the final fail Activity records the
                    // incomplete Saga.
                }
            }
            try {
                compensationActivities.fail(command, reason);
            } catch (RuntimeException ignored) {
                // Temporal retains the failed history even if the status callback is unavailable.
            }
            throw ApplicationFailure.newFailure(
                    "production onboarding Saga failed", "PRODUCTION_ONBOARDING_FAILED");
        }
    }

    private static ProductionOnboardingActivities stub(int attempts, Duration initialInterval) {
        RetryOptions retry =
                RetryOptions.newBuilder()
                        .setInitialInterval(initialInterval)
                        .setBackoffCoefficient(2.0)
                        .setMaximumInterval(Duration.ofSeconds(30))
                        .setMaximumAttempts(attempts)
                        .build();
        return Workflow.newActivityStub(
                ProductionOnboardingActivities.class,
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
