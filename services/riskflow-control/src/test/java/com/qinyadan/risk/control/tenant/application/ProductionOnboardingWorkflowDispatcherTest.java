package com.qinyadan.risk.control.tenant.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.tenant.domain.ProductionOnboardingWorkflowGateway;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepMapper;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskMapper;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ProductionOnboardingWorkflowDispatcherTest {
    @Test
    void startsTemporalIdempotentlyAndAdvancesToResourceRouting() {
        OnboardingTaskMapper taskMapper = mock(OnboardingTaskMapper.class);
        OnboardingStepMapper stepMapper = mock(OnboardingStepMapper.class);
        ProductionOnboardingWorkflowGateway gateway =
                mock(ProductionOnboardingWorkflowGateway.class);
        ProductionOnboardingWorkflowDispatcher dispatcher =
                new ProductionOnboardingWorkflowDispatcher(
                        taskMapper, stepMapper, gateway, new ObjectMapper());

        OnboardingTaskEntity task = task();
        OnboardingStepEntity start = step("START_WORKFLOW", "RUNNING");
        OnboardingStepEntity approval = step("APPROVAL", "DONE");
        approval.setExpectedInputJson(
                "{\"workspaceId\":\"workspace-1\","
                        + "\"environmentId\":\"environment-1\",\"releaseId\":\"release-1\"}");
        OnboardingStepEntity resource = step("RESOURCE_ROUTING", "PENDING");
        when(stepMapper.selectOne(any())).thenReturn(start, approval, resource);
        when(gateway.start(any())).thenReturn("riskflow-production-onboarding-task-1");

        dispatcher.dispatchOne(task);

        assertEquals("DONE", start.getStepStatus());
        assertEquals("RUNNING", resource.getStepStatus());
        assertEquals("RESOURCE_ROUTING", task.getCurrentStepCode());
        assertEquals(new BigDecimal("30.00"), task.getCompletionPercent());
        verify(gateway).start(any());
        verify(taskMapper).updateById(task);
    }

    private static OnboardingTaskEntity task() {
        OnboardingTaskEntity task = new OnboardingTaskEntity();
        task.setTaskId("task-1");
        task.setTenantId("tenant-1");
        task.setRelatedAppId("app-1");
        task.setReviewerUserId("reviewer-1");
        task.setRequestId("request-1");
        task.setTraceId("trace-1");
        task.setStatus("IN_PROGRESS");
        task.setCurrentStepCode("START_WORKFLOW");
        task.setRowVersion(1L);
        return task;
    }

    private static OnboardingStepEntity step(String code, String status) {
        OnboardingStepEntity step = new OnboardingStepEntity();
        step.setStepId("step-" + code);
        step.setTenantId("tenant-1");
        step.setTaskId("task-1");
        step.setStepCode(code);
        step.setStepStatus(status);
        step.setRowStatus("ACTIVE");
        step.setRetryCount(0);
        step.setRowVersion(1L);
        return step;
    }
}
