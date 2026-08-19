package com.qinyadan.risk.control.tenant.application;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingCommand;
import com.qinyadan.risk.control.release.application.ReleaseApplicationService;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingProgressMapper;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepMapper;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskMapper;
import com.qinyadan.risk.control.tenant.infrastructure.ProductionOnboardingResourceAdapter;
import org.junit.jupiter.api.Test;

class ProductionOnboardingActivityApplicationServiceTest {
    @Test
    void keepsTrafficClosedWhileRuntimeAckIsPending() {
        OnboardingTaskMapper taskMapper = mock(OnboardingTaskMapper.class);
        OnboardingStepMapper stepMapper = mock(OnboardingStepMapper.class);
        OnboardingProgressMapper progressMapper = mock(OnboardingProgressMapper.class);
        ProductionOnboardingResourceAdapter resourceAdapter =
                mock(ProductionOnboardingResourceAdapter.class);
        ReleaseApplicationService releaseService = mock(ReleaseApplicationService.class);
        ProductionOnboardingActivityApplicationService service =
                new ProductionOnboardingActivityApplicationService(
                        taskMapper,
                        stepMapper,
                        progressMapper,
                        resourceAdapter,
                        releaseService,
                        new ObjectMapper());
        OnboardingTaskEntity task = task();
        OnboardingStepEntity step = step();
        when(taskMapper.selectOne(any())).thenReturn(task);
        when(stepMapper.selectOne(any())).thenReturn(step);
        when(resourceAdapter.releaseStatus(command())).thenReturn("DEPLOYING");

        assertThrows(
                ProductionOnboardingPendingException.class,
                () -> service.execute(command(), "RUNTIME_ACK"));

        verify(resourceAdapter, never()).activate(any());
        verify(taskMapper, never()).updateById(any());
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

    private static OnboardingTaskEntity task() {
        OnboardingTaskEntity task = new OnboardingTaskEntity();
        task.setTaskId("task-1");
        task.setTenantId("tenant-1");
        task.setRelatedAppId("app-1");
        task.setTaskType("PRODUCTION_ONLINE");
        task.setStatus("IN_PROGRESS");
        task.setRowStatus("ACTIVE");
        task.setRowVersion(1L);
        return task;
    }

    private static OnboardingStepEntity step() {
        OnboardingStepEntity step = new OnboardingStepEntity();
        step.setStepId("step-1");
        step.setTenantId("tenant-1");
        step.setTaskId("task-1");
        step.setStepCode("RUNTIME_ACK");
        step.setStepStatus("RUNNING");
        step.setRowStatus("ACTIVE");
        step.setRowVersion(1L);
        return step;
    }
}
