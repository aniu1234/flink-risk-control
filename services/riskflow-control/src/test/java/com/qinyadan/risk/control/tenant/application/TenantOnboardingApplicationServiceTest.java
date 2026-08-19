package com.qinyadan.risk.control.tenant.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.tenant.api.ApplicationView;
import com.qinyadan.risk.control.tenant.api.CreateApplicationRequest;
import com.qinyadan.risk.control.tenant.api.CreateEnvironmentRequest;
import com.qinyadan.risk.control.tenant.api.CreateTenantRequest;
import com.qinyadan.risk.control.tenant.api.CreateWorkspaceRequest;
import com.qinyadan.risk.control.tenant.api.EnvironmentView;
import com.qinyadan.risk.control.tenant.api.TenantOnboardingRequest;
import com.qinyadan.risk.control.tenant.api.TenantView;
import com.qinyadan.risk.control.tenant.api.WorkspaceView;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TenantOnboardingApplicationServiceTest {
    private final TenantApplicationService tenantService = mock(TenantApplicationService.class);
    private final WorkspaceApplicationService workspaceService =
            mock(WorkspaceApplicationService.class);
    private final ApplicationApplicationService applicationService =
            mock(ApplicationApplicationService.class);
    private final EnvironmentApplicationService environmentService =
            mock(EnvironmentApplicationService.class);
    private final OnboardingTaskMapper taskMapper = mock(OnboardingTaskMapper.class);
    private final TenantOnboardingApplicationService service =
            new TenantOnboardingApplicationService(
                    tenantService,
                    workspaceService,
                    applicationService,
                    environmentService,
                    taskMapper);

    @Test
    @SuppressWarnings("unchecked")
    void provisionsDefaultScopeAndKeepsTenantPendingForRemainingTrialSteps() {
        TenantOnboardingRequest request = request(null, null);
        TenantView pending = tenant("PENDING");
        WorkspaceView workspace = workspace();
        ApplicationView application = application();
        EnvironmentView environment = environment("sandbox");

        when(taskMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        when(tenantService.create(
                        eq(request.tenant()), eq("operator-1"), eq("request-1"), eq("trace-1")))
                .thenReturn(pending);
        when(workspaceService.create(
                        eq("tenant-1"),
                        any(CreateWorkspaceRequest.class),
                        eq("operator-1"),
                        eq("request-1"),
                        eq("trace-1")))
                .thenReturn(workspace);
        when(applicationService.create(
                        eq("tenant-1"),
                        eq("workspace-1"),
                        eq(request.application()),
                        eq("operator-1"),
                        eq("request-1"),
                        eq("trace-1")))
                .thenReturn(application);
        when(environmentService.create(
                        eq("tenant-1"),
                        eq("workspace-1"),
                        eq("app-1"),
                        any(CreateEnvironmentRequest.class),
                        eq("operator-1"),
                        eq("request-1"),
                        eq("trace-1")))
                .thenReturn(environment);
        when(taskMapper.insert(any(OnboardingTaskEntity.class))).thenReturn(1);

        var result = service.onboard(request, "operator-1", "request-1", "trace-1");

        assertEquals("BASE_SCOPE_READY", result.status());
        assertEquals("PENDING", result.tenant().getStatus());
        assertEquals(List.of(environment), result.environments());
        ArgumentCaptor<CreateWorkspaceRequest> workspaceRequest =
                ArgumentCaptor.forClass(CreateWorkspaceRequest.class);
        verify(workspaceService)
                .create(
                        eq("tenant-1"),
                        workspaceRequest.capture(),
                        eq("operator-1"),
                        eq("request-1"),
                        eq("trace-1"));
        assertEquals("default", workspaceRequest.getValue().getWorkspaceCode());
        assertTrue(workspaceRequest.getValue().getDefaultWorkspace());

        ArgumentCaptor<OnboardingTaskEntity> task =
                ArgumentCaptor.forClass(OnboardingTaskEntity.class);
        verify(taskMapper).insert(task.capture());
        assertEquals("IN_PROGRESS", task.getValue().getStatus());
        assertEquals("request-1", task.getValue().getSourceRequestId());
        assertEquals("tenant-1", task.getValue().getTenantId());
        assertEquals("app-1", task.getValue().getRelatedAppId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void repeatedRequestIdIsRejectedBeforeCreatingResources() {
        when(taskMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);

        assertThrows(
                IllegalStateException.class,
                () -> service.onboard(request(null, null), "operator-1", "request-1", "trace-1"));

        verify(tenantService, never()).create(any(), any(), any(), any());
    }

    @Test
    void duplicateEnvironmentNamesAreRejectedBeforeDatabaseAccess() {
        List<CreateEnvironmentRequest> environments =
                List.of(environmentRequest("prod"), environmentRequest("prod"));

        assertThrows(
                IllegalArgumentException.class,
                () ->
                        service.onboard(
                                request(null, environments), "operator-1", "request-2", "trace-2"));

        verify(taskMapper, never()).selectCount(any());
        verify(tenantService, never()).create(any(), any(), any(), any());
    }

    @Test
    void requestIdIsMandatoryForProvisioningSideEffects() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.onboard(request(null, null), "operator-1", null, "trace-3"));

        verify(taskMapper, never()).selectCount(any());
        verify(tenantService, never()).create(any(), any(), any(), any());
    }

    private static TenantOnboardingRequest request(
            CreateWorkspaceRequest workspace, List<CreateEnvironmentRequest> environments) {
        CreateTenantRequest tenant = new CreateTenantRequest();
        tenant.setTenantCode("acme_demo");
        tenant.setTenantName("Acme Demo");
        CreateApplicationRequest application =
                new CreateApplicationRequest(
                        "checkout",
                        "Checkout Risk",
                        "ECOMMERCE",
                        "Asia/Shanghai",
                        "ACCOUNT",
                        "ecommerce",
                        true,
                        true,
                        null,
                        null,
                        "dev@example.com",
                        null,
                        30);
        return new TenantOnboardingRequest(tenant, workspace, application, environments);
    }

    private static CreateEnvironmentRequest environmentRequest(String name) {
        return new CreateEnvironmentRequest(
                name, "SYNC", "FAIL_CLOSED", "REVIEW", 3000, 1000, 2000, 2000, 60, 20, null, null);
    }

    private static TenantView tenant(String status) {
        return new TenantView(
                "tenant-1",
                "acme_demo",
                "Acme Demo",
                "Acme Demo",
                "TRIAL",
                "BASIC",
                "SHARED",
                status,
                "CN",
                "Asia/Shanghai",
                "Alice",
                "alice@example.com",
                LocalDateTime.now(),
                LocalDateTime.now());
    }

    private static WorkspaceView workspace() {
        return new WorkspaceView(
                "workspace-1",
                "tenant-1",
                "default",
                "Default Workspace",
                null,
                null,
                200,
                50,
                true,
                false,
                "ACTIVE",
                LocalDateTime.now(),
                LocalDateTime.now());
    }

    private static ApplicationView application() {
        return new ApplicationView(
                "app-1",
                "tenant-1",
                "workspace-1",
                "checkout",
                "Checkout Risk",
                "ECOMMERCE",
                "Asia/Shanghai",
                "ACCOUNT",
                "ecommerce",
                true,
                true,
                "DRAFT",
                LocalDateTime.now(),
                LocalDateTime.now());
    }

    private static EnvironmentView environment(String name) {
        return new EnvironmentView(
                "environment-1",
                "tenant-1",
                "app-1",
                "workspace-1",
                name,
                "SYNC",
                "FAIL_CLOSED",
                "REVIEW",
                3000,
                1000,
                2000,
                "OFFLINE",
                null,
                null,
                LocalDateTime.now(),
                LocalDateTime.now());
    }
}
