package com.qinyadan.risk.worker.onboarding;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingActivities;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingActivityResult;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingCommand;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingWorkflow;
import io.temporal.client.WorkflowOptions;
import io.temporal.testing.TestWorkflowEnvironment;
import io.temporal.worker.Worker;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProductionOnboardingWorkflowImplTest {
    @Test
    void executesCriticalPathInOrder() {
        try (TestWorkflowEnvironment environment = TestWorkflowEnvironment.newInstance()) {
            String taskQueue = "production-onboarding-test";
            RecordingActivities activities = new RecordingActivities();
            Worker worker = environment.newWorker(taskQueue);
            worker.registerWorkflowImplementationTypes(ProductionOnboardingWorkflowImpl.class);
            worker.registerActivitiesImplementations(activities);
            environment.start();

            ProductionOnboardingWorkflow workflow =
                    environment
                            .getWorkflowClient()
                            .newWorkflowStub(
                                    ProductionOnboardingWorkflow.class,
                                    WorkflowOptions.newBuilder()
                                            .setWorkflowId("workflow-test-1")
                                            .setTaskQueue(taskQueue)
                                            .build());
            ProductionOnboardingCommand command = command();
            workflow.execute(command);

            assertEquals(
                    List.of(
                            "RESOURCE_ROUTING",
                            "RUNTIME_PROFILE",
                            "INITIAL_RELEASE",
                            "RUNTIME_ACK",
                            "OPEN_TRAFFIC"),
                    activities.executedSteps);
        }
    }

    private static ProductionOnboardingCommand command() {
        return new ProductionOnboardingCommand(
                "task-1",
                "tenant-1",
                "workspace-1",
                "app-1",
                "environment-1",
                "release-1",
                "operator-1",
                "request-1",
                "trace-1");
    }

    private static final class RecordingActivities implements ProductionOnboardingActivities {
        private final List<String> executedSteps = new ArrayList<>();

        @Override
        public ProductionOnboardingActivityResult execute(
                ProductionOnboardingCommand command, String stepCode) {
            executedSteps.add(stepCode);
            return new ProductionOnboardingActivityResult(
                    command.taskId(), stepCode, "DONE", "resource-1", null);
        }

        @Override
        public void compensate(
                ProductionOnboardingCommand command, String stepCode, String reason) {}

        @Override
        public void fail(ProductionOnboardingCommand command, String reason) {}
    }
}
