package com.qinyadan.risk.control.tenant.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.release.infrastructure.ConfigReleaseEntity;
import com.qinyadan.risk.control.release.infrastructure.ConfigReleaseMapper;
import com.qinyadan.risk.control.tenant.api.CreateProductionOnboardingRequest;
import com.qinyadan.risk.control.tenant.api.ProductionOnboardingView;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingProgressEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingProgressMapper;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepMapper;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskMapper;
import com.qinyadan.risk.platform.id.RiskIds;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductionOnboardingApplicationService {
    private static final List<StepDefinition> STEPS =
            List.of(
                    new StepDefinition("APPROVAL", "生产上线审批", "PLATFORM"),
                    new StepDefinition("START_WORKFLOW", "启动生产上线工作流", "SYSTEM"),
                    new StepDefinition("RESOURCE_ROUTING", "分配生产资源路由", "PLATFORM"),
                    new StepDefinition("RUNTIME_PROFILE", "生成运行时画像", "SYSTEM"),
                    new StepDefinition("INITIAL_RELEASE", "发布初始规则快照", "SYSTEM"),
                    new StepDefinition("RUNTIME_ACK", "等待运行时组件确认", "SYSTEM"),
                    new StepDefinition("OPEN_TRAFFIC", "开放生产流量", "SYSTEM"));

    private final WorkspaceApplicationService workspaceService;
    private final ApplicationApplicationService applicationService;
    private final EnvironmentApplicationService environmentService;
    private final ConfigReleaseMapper releaseMapper;
    private final OnboardingTaskMapper taskMapper;
    private final OnboardingStepMapper stepMapper;
    private final OnboardingProgressMapper progressMapper;
    private final ObjectMapper objectMapper;

    public ProductionOnboardingApplicationService(
            WorkspaceApplicationService workspaceService,
            ApplicationApplicationService applicationService,
            EnvironmentApplicationService environmentService,
            ConfigReleaseMapper releaseMapper,
            OnboardingTaskMapper taskMapper,
            OnboardingStepMapper stepMapper,
            OnboardingProgressMapper progressMapper,
            ObjectMapper objectMapper) {
        this.workspaceService = workspaceService;
        this.applicationService = applicationService;
        this.environmentService = environmentService;
        this.releaseMapper = releaseMapper;
        this.taskMapper = taskMapper;
        this.stepMapper = stepMapper;
        this.progressMapper = progressMapper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ProductionOnboardingView create(
            String tenantId,
            CreateProductionOnboardingRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        require(tenantId, "tenantId");
        require(requestId, "X-Request-Id");
        if (request == null) throw new IllegalArgumentException("request is required");
        require(request.workspaceId(), "workspaceId");
        require(request.appId(), "appId");
        require(request.environmentId(), "environmentId");
        require(request.releaseId(), "releaseId");

        OnboardingTaskEntity existing =
                taskMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTenantId, tenantId)
                                .eq(OnboardingTaskEntity::getTaskType, "PRODUCTION_ONLINE")
                                .eq(OnboardingTaskEntity::getSourceRequestId, requestId)
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (existing != null) return toView(existing);

        workspaceService.get(tenantId, request.workspaceId());
        applicationService.get(tenantId, request.workspaceId(), request.appId());
        var environment =
                environmentService.get(
                        tenantId, request.workspaceId(), request.appId(), request.environmentId());
        if (!"prod".equalsIgnoreCase(environment.environment())) {
            throw new IllegalArgumentException(
                    "production onboarding requires the prod environment");
        }
        ConfigReleaseEntity release =
                releaseMapper.selectOne(
                        new LambdaQueryWrapper<ConfigReleaseEntity>()
                                .eq(ConfigReleaseEntity::getReleaseId, request.releaseId())
                                .eq(ConfigReleaseEntity::getTenantId, tenantId)
                                .eq(ConfigReleaseEntity::getWorkspaceId, request.workspaceId())
                                .eq(ConfigReleaseEntity::getAppId, request.appId())
                                .eq(ConfigReleaseEntity::getEnvironmentId, request.environmentId())
                                .eq(ConfigReleaseEntity::getReleaseStatus, "APPROVED")
                                .eq(ConfigReleaseEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (release == null)
            throw new IllegalArgumentException("an APPROVED initial release is required");

        long activeTasks =
                taskMapper.selectCount(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTenantId, tenantId)
                                .eq(OnboardingTaskEntity::getTaskType, "PRODUCTION_ONLINE")
                                .eq(OnboardingTaskEntity::getRelatedAppId, request.appId())
                                .in(
                                        OnboardingTaskEntity::getStatus,
                                        List.of("WAIT_REVIEW", "IN_PROGRESS", "BLOCKED"))
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE"));
        if (activeTasks > 0)
            throw new IllegalStateException("an active production onboarding task already exists");

        LocalDateTime now = LocalDateTime.now();
        OnboardingTaskEntity task = new OnboardingTaskEntity();
        task.setTaskId(RiskIds.onboardingTaskId());
        task.setTenantId(tenantId);
        task.setTaskType("PRODUCTION_ONLINE");
        task.setStatus("WAIT_REVIEW");
        task.setOwnerUserId(operatorId);
        task.setCurrentStepCode("APPROVAL");
        task.setCompletionPercent(new BigDecimal("10.00"));
        task.setRelatedAppId(request.appId());
        task.setSlaDueAt(now.plusDays(2));
        task.setRowStatus("ACTIVE");
        task.setCreatedAt(now);
        task.setCreatedBy(operatorId);
        task.setUpdatedAt(now);
        task.setUpdatedBy(operatorId);
        task.setRowVersion(1L);
        task.setRequestId(requestId);
        task.setTraceId(traceId);
        task.setSourceRequestId(requestId);
        taskMapper.insert(task);

        String input =
                writeJson(
                        Map.of(
                                "workspaceId", request.workspaceId(),
                                "environmentId", request.environmentId(),
                                "releaseId", request.releaseId(),
                                "reason", request.reason() == null ? "" : request.reason()));
        for (StepDefinition definition : STEPS) {
            boolean approval = "APPROVAL".equals(definition.code());
            insertStep(
                    task,
                    definition,
                    approval ? "RUNNING" : "PENDING",
                    input,
                    operatorId,
                    requestId,
                    traceId,
                    now);
            insertProgress(
                    task,
                    request.environmentId(),
                    definition,
                    approval ? "IN_PROGRESS" : "PENDING",
                    operatorId,
                    requestId,
                    traceId,
                    now);
        }
        return toView(task);
    }

    @Transactional
    public ProductionOnboardingView approve(
            String tenantId,
            String taskId,
            String reviewerId,
            String comment,
            String requestId,
            String traceId) {
        require(reviewerId, "trusted reviewerId");
        OnboardingTaskEntity task = requireTask(tenantId, taskId);
        if ("IN_PROGRESS".equals(task.getStatus()) && reviewerId.equals(task.getReviewerUserId())) {
            return toView(task);
        }
        if (!"WAIT_REVIEW".equals(task.getStatus())) {
            throw new IllegalStateException(
                    "task cannot be approved from status: " + task.getStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        task.setStatus("IN_PROGRESS");
        task.setReviewerUserId(reviewerId);
        task.setCurrentStepCode("START_WORKFLOW");
        task.setCompletionPercent(new BigDecimal("20.00"));
        touch(task, reviewerId, requestId, traceId, now);
        taskMapper.updateById(task);
        completeStep(
                tenantId,
                taskId,
                "APPROVAL",
                reviewerId,
                writeJson(
                        Map.of("decision", "APPROVED", "comment", comment == null ? "" : comment)),
                now);
        completeProgress(tenantId, taskId, "APPROVAL", reviewerId, now);
        startStep(tenantId, taskId, "START_WORKFLOW", reviewerId, now);
        startProgress(tenantId, taskId, "START_WORKFLOW", reviewerId, now);
        return toView(task);
    }

    @Transactional
    public ProductionOnboardingView reject(
            String tenantId,
            String taskId,
            String reviewerId,
            String comment,
            String requestId,
            String traceId) {
        require(reviewerId, "trusted reviewerId");
        require(comment, "comment");
        OnboardingTaskEntity task = requireTask(tenantId, taskId);
        if (!"WAIT_REVIEW".equals(task.getStatus())) {
            throw new IllegalStateException(
                    "task cannot be rejected from status: " + task.getStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        task.setStatus("CANCELLED");
        task.setReviewerUserId(reviewerId);
        task.setFailureReason(comment.trim());
        task.setCompletionPercent(new BigDecimal("10.00"));
        touch(task, reviewerId, requestId, traceId, now);
        taskMapper.updateById(task);
        blockStep(tenantId, taskId, "APPROVAL", reviewerId, comment.trim(), now);
        skipPendingSteps(tenantId, taskId, reviewerId, now);
        return toView(task);
    }

    public ProductionOnboardingView get(String tenantId, String taskId) {
        return toView(requireTask(tenantId, taskId));
    }

    public List<ProductionOnboardingView> list(String tenantId) {
        return taskMapper
                .selectList(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTenantId, tenantId)
                                .eq(OnboardingTaskEntity::getTaskType, "PRODUCTION_ONLINE")
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(OnboardingTaskEntity::getCreatedAt))
                .stream()
                .map(this::toView)
                .toList();
    }

    private void insertStep(
            OnboardingTaskEntity task,
            StepDefinition definition,
            String status,
            String input,
            String operatorId,
            String requestId,
            String traceId,
            LocalDateTime now) {
        OnboardingStepEntity step = new OnboardingStepEntity();
        step.setStepId(RiskIds.onboardingStepId());
        step.setTenantId(task.getTenantId());
        step.setTaskId(task.getTaskId());
        step.setStepCode(definition.code());
        step.setStepName(definition.name());
        step.setStepStatus(status);
        step.setStepExecutor(definition.executor());
        step.setExpectedInputJson(input);
        step.setStartAt("RUNNING".equals(status) ? now : null);
        step.setDueAt(task.getSlaDueAt());
        step.setRetryCount(0);
        step.setRowStatus("ACTIVE");
        step.setCreatedAt(now);
        step.setCreatedBy(operatorId);
        step.setUpdatedAt(now);
        step.setUpdatedBy(operatorId);
        step.setRowVersion(1L);
        step.setRequestId(requestId);
        step.setTraceId(traceId);
        stepMapper.insert(step);
    }

    private void insertProgress(
            OnboardingTaskEntity task,
            String environmentId,
            StepDefinition definition,
            String status,
            String operatorId,
            String requestId,
            String traceId,
            LocalDateTime now) {
        OnboardingProgressEntity progress = new OnboardingProgressEntity();
        progress.setProgressId(RiskIds.onboardingProgressId());
        progress.setTenantId(task.getTenantId());
        progress.setTaskId(task.getTaskId());
        progress.setTaskType("PRODUCTION_ONLINE");
        progress.setMilestoneCode(definition.code());
        progress.setMilestoneName(definition.name());
        progress.setMilestoneStatus(status);
        progress.setSourceType("SYSTEM");
        progress.setSourceObjectType("ONBOARDING_TASK");
        progress.setSourceObjectId(task.getTaskId());
        progress.setRelatedAppId(task.getRelatedAppId());
        progress.setRelatedEnvironmentId(environmentId);
        progress.setOwnerUserId(operatorId);
        progress.setStartedAt("IN_PROGRESS".equals(status) ? now : null);
        progress.setDueAt(task.getSlaDueAt());
        progress.setProgressPercent(BigDecimal.ZERO);
        progress.setRetryCount(0);
        progress.setSlaBreached(false);
        progress.setCriticalPath(true);
        progress.setRowStatus("ACTIVE");
        progress.setCreatedAt(now);
        progress.setCreatedBy(operatorId);
        progress.setUpdatedAt(now);
        progress.setUpdatedBy(operatorId);
        progress.setRowVersion(1L);
        progress.setRequestId(requestId);
        progress.setTraceId(traceId);
        progress.setSourceRequestId(requestId);
        progressMapper.insert(progress);
    }

    private ProductionOnboardingView toView(OnboardingTaskEntity task) {
        List<ProductionOnboardingView.Step> steps =
                stepMapper
                        .selectList(
                                new LambdaQueryWrapper<OnboardingStepEntity>()
                                        .eq(OnboardingStepEntity::getTenantId, task.getTenantId())
                                        .eq(OnboardingStepEntity::getTaskId, task.getTaskId())
                                        .eq(OnboardingStepEntity::getRowStatus, "ACTIVE")
                                        .orderByAsc(OnboardingStepEntity::getCreatedAt))
                        .stream()
                        .map(
                                step ->
                                        new ProductionOnboardingView.Step(
                                                step.getStepCode(),
                                                step.getStepName(),
                                                step.getStepStatus(),
                                                step.getStepExecutor(),
                                                step.getRetryCount(),
                                                step.getBlockingReason(),
                                                step.getStartAt(),
                                                step.getDoneAt()))
                        .toList();
        return new ProductionOnboardingView(
                task.getTaskId(),
                task.getTenantId(),
                task.getStatus(),
                task.getOwnerUserId(),
                task.getReviewerUserId(),
                task.getCurrentStepCode(),
                task.getFailureReason(),
                task.getCompletionPercent(),
                task.getRelatedAppId(),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                steps);
    }

    private OnboardingTaskEntity requireTask(String tenantId, String taskId) {
        OnboardingTaskEntity task =
                taskMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTenantId, tenantId)
                                .eq(OnboardingTaskEntity::getTaskId, taskId)
                                .eq(OnboardingTaskEntity::getTaskType, "PRODUCTION_ONLINE")
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (task == null)
            throw new IllegalArgumentException("production onboarding task not found");
        return task;
    }

    private void completeStep(
            String tenantId,
            String taskId,
            String code,
            String operatorId,
            String output,
            LocalDateTime now) {
        OnboardingStepEntity step = requireStep(tenantId, taskId, code);
        step.setStepStatus("DONE");
        step.setActualOutputJson(output);
        step.setDoneAt(now);
        updateStep(step, operatorId, now);
    }

    private void startStep(
            String tenantId, String taskId, String code, String operatorId, LocalDateTime now) {
        OnboardingStepEntity step = requireStep(tenantId, taskId, code);
        step.setStepStatus("RUNNING");
        step.setStartAt(now);
        updateStep(step, operatorId, now);
    }

    private void blockStep(
            String tenantId,
            String taskId,
            String code,
            String operatorId,
            String reason,
            LocalDateTime now) {
        OnboardingStepEntity step = requireStep(tenantId, taskId, code);
        step.setStepStatus("BLOCKED");
        step.setBlockingReason(reason);
        step.setDoneAt(now);
        updateStep(step, operatorId, now);
    }

    private void skipPendingSteps(
            String tenantId, String taskId, String operatorId, LocalDateTime now) {
        for (OnboardingStepEntity step :
                stepMapper.selectList(
                        new LambdaQueryWrapper<OnboardingStepEntity>()
                                .eq(OnboardingStepEntity::getTenantId, tenantId)
                                .eq(OnboardingStepEntity::getTaskId, taskId)
                                .eq(OnboardingStepEntity::getStepStatus, "PENDING"))) {
            step.setStepStatus("SKIPPED");
            step.setDoneAt(now);
            updateStep(step, operatorId, now);
        }
    }

    private OnboardingStepEntity requireStep(String tenantId, String taskId, String code) {
        OnboardingStepEntity step =
                stepMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingStepEntity>()
                                .eq(OnboardingStepEntity::getTenantId, tenantId)
                                .eq(OnboardingStepEntity::getTaskId, taskId)
                                .eq(OnboardingStepEntity::getStepCode, code)
                                .eq(OnboardingStepEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (step == null) throw new IllegalStateException("onboarding step not found: " + code);
        return step;
    }

    private void updateStep(OnboardingStepEntity step, String operatorId, LocalDateTime now) {
        step.setUpdatedAt(now);
        step.setUpdatedBy(operatorId);
        step.setRowVersion(step.getRowVersion() + 1L);
        stepMapper.updateById(step);
    }

    private void completeProgress(
            String tenantId, String taskId, String code, String operatorId, LocalDateTime now) {
        OnboardingProgressEntity progress = requireProgress(tenantId, taskId, code);
        progress.setMilestoneStatus("DONE");
        progress.setApproverUserId(operatorId);
        progress.setCompletedAt(now);
        progress.setProgressPercent(new BigDecimal("100.00"));
        updateProgress(progress, operatorId, now);
    }

    private void startProgress(
            String tenantId, String taskId, String code, String operatorId, LocalDateTime now) {
        OnboardingProgressEntity progress = requireProgress(tenantId, taskId, code);
        progress.setMilestoneStatus("IN_PROGRESS");
        progress.setStartedAt(now);
        updateProgress(progress, operatorId, now);
    }

    private OnboardingProgressEntity requireProgress(String tenantId, String taskId, String code) {
        OnboardingProgressEntity progress =
                progressMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingProgressEntity>()
                                .eq(OnboardingProgressEntity::getTenantId, tenantId)
                                .eq(OnboardingProgressEntity::getTaskId, taskId)
                                .eq(OnboardingProgressEntity::getMilestoneCode, code)
                                .eq(OnboardingProgressEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (progress == null)
            throw new IllegalStateException("onboarding progress not found: " + code);
        return progress;
    }

    private void updateProgress(
            OnboardingProgressEntity progress, String operatorId, LocalDateTime now) {
        progress.setUpdatedAt(now);
        progress.setUpdatedBy(operatorId);
        progress.setRowVersion(progress.getRowVersion() + 1L);
        progressMapper.updateById(progress);
    }

    private void touch(
            OnboardingTaskEntity task,
            String operatorId,
            String requestId,
            String traceId,
            LocalDateTime now) {
        task.setUpdatedAt(now);
        task.setUpdatedBy(operatorId);
        task.setRowVersion(task.getRowVersion() + 1L);
        task.setRequestId(requestId);
        task.setTraceId(traceId);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "cannot serialize onboarding workflow input", exception);
        }
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " is required");
    }

    private record StepDefinition(String code, String name, String executor) {}
}
