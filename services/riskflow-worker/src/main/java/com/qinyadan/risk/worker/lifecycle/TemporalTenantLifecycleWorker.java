package com.qinyadan.risk.worker.lifecycle;

import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowClientOptions;
import io.temporal.serviceclient.WorkflowServiceStubs;
import io.temporal.serviceclient.WorkflowServiceStubsOptions;
import io.temporal.worker.Worker;
import io.temporal.worker.WorkerFactory;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "riskflow.worker.tenant-lifecycle.enabled", havingValue = "true")
public class TemporalTenantLifecycleWorker {
    private final ControlPlaneTenantLifecycleActivities activities;
    private final String target;
    private final String namespace;
    private final String taskQueue;
    private WorkflowServiceStubs serviceStubs;
    private WorkerFactory workerFactory;

    public TemporalTenantLifecycleWorker(
            ControlPlaneTenantLifecycleActivities activities,
            @Value("${riskflow.worker.tenant-lifecycle.temporal-target:127.0.0.1:7233}")
                    String target,
            @Value("${riskflow.worker.tenant-lifecycle.temporal-namespace:default}")
                    String namespace,
            @Value("${riskflow.worker.tenant-lifecycle.task-queue:riskflow-tenant-lifecycle}")
                    String taskQueue) {
        this.activities = activities;
        this.target = target;
        this.namespace = namespace;
        this.taskQueue = taskQueue;
    }

    @PostConstruct
    void start() {
        serviceStubs =
                WorkflowServiceStubs.newServiceStubs(
                        WorkflowServiceStubsOptions.newBuilder().setTarget(target).build());
        WorkflowClient client =
                WorkflowClient.newInstance(
                        serviceStubs,
                        WorkflowClientOptions.newBuilder().setNamespace(namespace).build());
        workerFactory = WorkerFactory.newInstance(client);
        Worker worker = workerFactory.newWorker(taskQueue);
        worker.registerWorkflowImplementationTypes(TenantLifecycleWorkflowImpl.class);
        worker.registerActivitiesImplementations(activities);
        workerFactory.start();
    }

    @PreDestroy
    void stop() {
        if (workerFactory != null) workerFactory.shutdown();
        if (serviceStubs != null) serviceStubs.shutdown();
    }
}
