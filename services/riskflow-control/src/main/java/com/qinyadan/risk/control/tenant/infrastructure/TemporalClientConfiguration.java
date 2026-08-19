package com.qinyadan.risk.control.tenant.infrastructure;

import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowClientOptions;
import io.temporal.serviceclient.WorkflowServiceStubs;
import io.temporal.serviceclient.WorkflowServiceStubsOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class TemporalClientConfiguration {
    @Bean(destroyMethod = "shutdown")
    WorkflowServiceStubs temporalServiceStubs(
            @Value("${riskflow.temporal.target:127.0.0.1:7233}") String target) {
        return WorkflowServiceStubs.newServiceStubs(
                WorkflowServiceStubsOptions.newBuilder().setTarget(target).build());
    }

    @Bean
    WorkflowClient temporalWorkflowClient(
            WorkflowServiceStubs serviceStubs,
            @Value("${riskflow.temporal.namespace:default}") String namespace) {
        return WorkflowClient.newInstance(
                serviceStubs, WorkflowClientOptions.newBuilder().setNamespace(namespace).build());
    }
}
