package com.qinyadan.risk.control.tenant.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.tenant.api.ApplicationView;
import com.qinyadan.risk.control.tenant.api.CreateEnvironmentRequest;
import com.qinyadan.risk.control.tenant.api.CreateWorkspaceRequest;
import com.qinyadan.risk.control.tenant.api.EnvironmentView;
import com.qinyadan.risk.control.tenant.api.TenantOnboardingRequest;
import com.qinyadan.risk.control.tenant.api.TenantOnboardingView;
import com.qinyadan.risk.control.tenant.api.TenantView;
import com.qinyadan.risk.control.tenant.api.WorkspaceView;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskMapper;
import com.qinyadan.risk.platform.id.RiskIds;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantOnboardingApplicationService {
    private final TenantApplicationService tenantService;
    private final WorkspaceApplicationService workspaceService;
    private final ApplicationApplicationService applicationService;
    private final EnvironmentApplicationService environmentService;
    private final OnboardingTaskMapper onboardingTaskMapper;

    public TenantOnboardingApplicationService(
            TenantApplicationService tenantService,
            WorkspaceApplicationService workspaceService,
            ApplicationApplicationService applicationService,
            EnvironmentApplicationService environmentService,
            OnboardingTaskMapper onboardingTaskMapper) {
        this.tenantService = tenantService;
        this.workspaceService = workspaceService;
        this.applicationService = applicationService;
        this.environmentService = environmentService;
        this.onboardingTaskMapper = onboardingTaskMapper;
    }

    @Transactional
    public TenantOnboardingView onboard(
            TenantOnboardingRequest request, String operatorId, String requestId, String traceId) {
        validate(request, requestId);
        rejectProcessedRequest(requestId);

        CreateWorkspaceRequest workspaceRequest = normalizeWorkspace(request.workspace());
        List<CreateEnvironmentRequest> environmentRequests =
                defaultEnvironments(request.environments());

        try {
            TenantView pendingTenant =
                    tenantService.create(request.tenant(), operatorId, requestId, traceId);
            WorkspaceView workspace =
                    workspaceService.create(
                            pendingTenant.getTenantId(),
                            workspaceRequest,
                            operatorId,
                            requestId,
                            traceId);
            ApplicationView application =
                    applicationService.create(
                            pendingTenant.getTenantId(),
                            workspace.getWorkspaceId(),
                            request.application(),
                            operatorId,
                            requestId,
                            traceId);
            List<EnvironmentView> environments =
                    environmentRequests.stream()
                            .map(
                                    environment ->
                                            environmentService.create(
                                                    pendingTenant.getTenantId(),
                                                    workspace.getWorkspaceId(),
                                                    application.appId(),
                                                    environment,
                                                    operatorId,
                                                    requestId,
                                                    traceId))
                            .toList();
            OnboardingTaskEntity task =
                    startedTask(
                            pendingTenant.getTenantId(),
                            application.appId(),
                            operatorId,
                            requestId,
                            traceId);
            if (onboardingTaskMapper.insert(task) != 1) {
                throw new IllegalStateException("onboarding task was not persisted");
            }
            return new TenantOnboardingView(
                    task.getTaskId(),
                    "BASE_SCOPE_READY",
                    pendingTenant,
                    workspace,
                    application,
                    environments);
        } catch (DuplicateKeyException e) {
            throw new IllegalStateException(
                    "tenant onboarding conflicts with an existing code or request ID", e);
        }
    }

    private void rejectProcessedRequest(String requestId) {
        long count =
                onboardingTaskMapper.selectCount(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getSourceRequestId, requestId)
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE"));
        if (count > 0) {
            throw new IllegalStateException(
                    "onboarding request has already been processed: " + requestId);
        }
    }

    private static void validate(TenantOnboardingRequest request, String requestId) {
        if (request == null) {
            throw new IllegalArgumentException("request must not be null");
        }
        if (request.tenant() == null) {
            throw new IllegalArgumentException("tenant must not be null");
        }
        if (request.application() == null) {
            throw new IllegalArgumentException("application must not be null");
        }
        if (requestId == null || requestId.isBlank()) {
            throw new IllegalArgumentException("X-Request-Id must not be blank");
        }
        if (requestId.length() > 64) {
            throw new IllegalArgumentException("X-Request-Id must not exceed 64 characters");
        }

        Set<String> names = new HashSet<>();
        for (CreateEnvironmentRequest environment : defaultEnvironments(request.environments())) {
            if (environment == null || environment.environment() == null) {
                throw new IllegalArgumentException("environment item and name must not be null");
            }
            if (!names.add(environment.environment().trim())) {
                throw new IllegalArgumentException("environment names must be unique");
            }
        }
    }

    private static CreateWorkspaceRequest normalizeWorkspace(CreateWorkspaceRequest request) {
        if (request != null) {
            CreateWorkspaceRequest value = new CreateWorkspaceRequest();
            value.setWorkspaceCode(request.getWorkspaceCode());
            value.setWorkspaceName(request.getWorkspaceName());
            value.setDescription(request.getDescription());
            value.setOwnerMemberId(request.getOwnerMemberId());
            value.setMaxMembers(request.getMaxMembers());
            value.setMaxApps(request.getMaxApps());
            value.setDefaultWorkspace(true);
            value.setIsolated(request.getIsolated());
            return value;
        }
        CreateWorkspaceRequest value = new CreateWorkspaceRequest();
        value.setWorkspaceCode("default");
        value.setWorkspaceName("Default Workspace");
        value.setDefaultWorkspace(true);
        return value;
    }

    private static List<CreateEnvironmentRequest> defaultEnvironments(
            List<CreateEnvironmentRequest> environments) {
        if (environments != null && !environments.isEmpty()) {
            return environments;
        }
        return List.of(
                new CreateEnvironmentRequest(
                        "sandbox",
                        "SYNC",
                        "FAIL_CLOSED",
                        "REVIEW",
                        3000,
                        1000,
                        2000,
                        2000,
                        60,
                        20,
                        null,
                        null));
    }

    private static OnboardingTaskEntity startedTask(
            String tenantId, String appId, String operatorId, String requestId, String traceId) {
        LocalDateTime now = LocalDateTime.now();
        OnboardingTaskEntity task = new OnboardingTaskEntity();
        task.setTaskId(RiskIds.onboardingTaskId());
        task.setTenantId(tenantId);
        task.setTaskType("TRIAL_SETUP");
        task.setStatus("IN_PROGRESS");
        task.setOwnerUserId(operatorId);
        task.setCurrentStepCode("BASE_SCOPE_READY");
        task.setCompletionPercent(new BigDecimal("40.00"));
        task.setRelatedAppId(appId);
        task.setRowStatus("ACTIVE");
        task.setCreatedAt(now);
        task.setUpdatedAt(now);
        task.setCreatedBy(operatorId);
        task.setUpdatedBy(operatorId);
        task.setRowVersion(1L);
        task.setRequestId(requestId);
        task.setTraceId(traceId);
        task.setSourceRequestId(requestId);
        return task;
    }
}
