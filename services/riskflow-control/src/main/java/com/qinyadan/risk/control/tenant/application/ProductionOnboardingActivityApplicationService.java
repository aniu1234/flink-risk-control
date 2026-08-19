package com.qinyadan.risk.control.tenant.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingActivityResult;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingCommand;
import com.qinyadan.risk.control.release.application.ReleaseApplicationService;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingProgressEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingProgressMapper;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepMapper;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskMapper;
import com.qinyadan.risk.control.tenant.infrastructure.ProductionOnboardingResourceAdapter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductionOnboardingActivityApplicationService {
    private static final Map<String, Transition> TRANSITIONS =
            Map.of(
                    "RESOURCE_ROUTING", new Transition("RUNTIME_PROFILE", new BigDecimal("45.00")),
                    "RUNTIME_PROFILE", new Transition("INITIAL_RELEASE", new BigDecimal("60.00")),
                    "INITIAL_RELEASE", new Transition("RUNTIME_ACK", new BigDecimal("75.00")),
                    "RUNTIME_ACK", new Transition("OPEN_TRAFFIC", new BigDecimal("90.00")),
                    "OPEN_TRAFFIC", new Transition(null, new BigDecimal("100.00")));

    private final OnboardingTaskMapper taskMapper;
    private final OnboardingStepMapper stepMapper;
    private final OnboardingProgressMapper progressMapper;
    private final ProductionOnboardingResourceAdapter resourceAdapter;
    private final ReleaseApplicationService releaseService;
    private final ObjectMapper objectMapper;

    public ProductionOnboardingActivityApplicationService(
            OnboardingTaskMapper taskMapper,
            OnboardingStepMapper stepMapper,
            OnboardingProgressMapper progressMapper,
            ProductionOnboardingResourceAdapter resourceAdapter,
            ReleaseApplicationService releaseService,
            ObjectMapper objectMapper) {
        this.taskMapper = taskMapper;
        this.stepMapper = stepMapper;
        this.progressMapper = progressMapper;
        this.resourceAdapter = resourceAdapter;
        this.releaseService = releaseService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ProductionOnboardingActivityResult execute(
            ProductionOnboardingCommand command, String stepCode) {
        validate(command, stepCode);
        OnboardingTaskEntity task = requireTask(command);
        OnboardingStepEntity step = requireStep(command, stepCode);
        if ("DONE".equals(step.getStepStatus())) {
            return new ProductionOnboardingActivityResult(
                    command.taskId(), stepCode, "DONE", null, step.getActualOutputJson());
        }
        if (!"IN_PROGRESS".equals(task.getStatus())) {
            throw new IllegalStateException(
                    "production onboarding task is not executable: " + task.getStatus());
        }
        start(step, command);
        String resourceId =
                switch (stepCode) {
                    case "RESOURCE_ROUTING" -> resourceAdapter.assignRoute(command);
                    case "RUNTIME_PROFILE" -> resourceAdapter.buildRuntimeProfile(command);
                    case "INITIAL_RELEASE" -> deploy(command);
                    case "RUNTIME_ACK" -> awaitAck(command);
                    case "OPEN_TRAFFIC" -> resourceAdapter.activate(command);
                    default ->
                            throw new IllegalArgumentException(
                                    "unsupported production onboarding step: " + stepCode);
                };
        complete(task, step, command, stepCode, resourceId);
        return new ProductionOnboardingActivityResult(
                command.taskId(), stepCode, "DONE", resourceId, null);
    }

    @Transactional
    public void compensate(ProductionOnboardingCommand command, String stepCode, String reason) {
        validate(command, stepCode);
        requireTask(command);
        resourceAdapter.compensate(command, stepCode);
        OnboardingStepEntity step = requireStep(command, stepCode);
        step.setStepStatus("BLOCKED");
        step.setBlockingReason(safeReason(reason));
        step.setUpdatedAt(LocalDateTime.now());
        step.setUpdatedBy(command.operatorId());
        step.setRowVersion(step.getRowVersion() + 1L);
        stepMapper.updateById(step);
        updateProgress(command, stepCode, "BLOCKED", BigDecimal.ZERO, safeReason(reason));
    }

    @Transactional
    public void fail(ProductionOnboardingCommand command, String reason) {
        OnboardingTaskEntity task = requireTask(command);
        LocalDateTime now = LocalDateTime.now();
        task.setStatus("FAILED");
        task.setFailureReason(safeReason(reason));
        task.setUpdatedAt(now);
        task.setUpdatedBy(command.operatorId());
        task.setRowVersion(task.getRowVersion() + 1L);
        taskMapper.updateById(task);
        for (OnboardingStepEntity step :
                stepMapper.selectList(
                        new LambdaQueryWrapper<OnboardingStepEntity>()
                                .eq(OnboardingStepEntity::getTenantId, command.tenantId())
                                .eq(OnboardingStepEntity::getTaskId, command.taskId())
                                .in(
                                        OnboardingStepEntity::getStepStatus,
                                        List.of("PENDING", "RUNNING")))) {
            step.setStepStatus("RUNNING".equals(step.getStepStatus()) ? "BLOCKED" : "SKIPPED");
            step.setBlockingReason(
                    "BLOCKED".equals(step.getStepStatus()) ? safeReason(reason) : null);
            step.setDoneAt(now);
            step.setUpdatedAt(now);
            step.setUpdatedBy(command.operatorId());
            step.setRowVersion(step.getRowVersion() + 1L);
            stepMapper.updateById(step);
        }
    }

    private String deploy(ProductionOnboardingCommand command) {
        String status = resourceAdapter.releaseStatus(command);
        if ("APPROVED".equals(status)) {
            releaseService.deploy(
                    command.tenantId(),
                    command.workspaceId(),
                    command.appId(),
                    command.environmentId(),
                    command.releaseId(),
                    command.operatorId(),
                    command.requestId(),
                    command.traceId());
        } else if (!"DEPLOYING".equals(status) && !"ACTIVE".equals(status)) {
            throw new IllegalStateException("initial release cannot deploy from status: " + status);
        }
        return command.releaseId();
    }

    private String awaitAck(ProductionOnboardingCommand command) {
        String status = resourceAdapter.releaseStatus(command);
        if (!"ACTIVE".equals(status)) {
            throw new ProductionOnboardingPendingException(
                    "runtime ACK is pending for release " + command.releaseId());
        }
        return command.releaseId();
    }

    private void complete(
            OnboardingTaskEntity task,
            OnboardingStepEntity step,
            ProductionOnboardingCommand command,
            String stepCode,
            String resourceId) {
        LocalDateTime now = LocalDateTime.now();
        step.setStepStatus("DONE");
        step.setActualOutputJson(json(Map.of("resourceId", resourceId == null ? "" : resourceId)));
        step.setDoneAt(now);
        step.setUpdatedAt(now);
        step.setUpdatedBy(command.operatorId());
        step.setRowVersion(step.getRowVersion() + 1L);
        stepMapper.updateById(step);
        updateProgress(command, stepCode, "DONE", new BigDecimal("100.00"), null);

        Transition transition = TRANSITIONS.get(stepCode);
        task.setCompletionPercent(transition.percent());
        task.setCurrentStepCode(transition.nextStep() == null ? "DONE" : transition.nextStep());
        task.setStatus(transition.nextStep() == null ? "DONE" : "IN_PROGRESS");
        task.setUpdatedAt(now);
        task.setUpdatedBy(command.operatorId());
        task.setRowVersion(task.getRowVersion() + 1L);
        taskMapper.updateById(task);
        if (transition.nextStep() != null) {
            OnboardingStepEntity next = requireStep(command, transition.nextStep());
            start(next, command);
            updateProgress(command, transition.nextStep(), "IN_PROGRESS", BigDecimal.ZERO, null);
        }
    }

    private void start(OnboardingStepEntity step, ProductionOnboardingCommand command) {
        if ("RUNNING".equals(step.getStepStatus())) return;
        if (!"PENDING".equals(step.getStepStatus())) {
            throw new IllegalStateException("step cannot run from status: " + step.getStepStatus());
        }
        step.setStepStatus("RUNNING");
        step.setStartAt(LocalDateTime.now());
        step.setUpdatedAt(LocalDateTime.now());
        step.setUpdatedBy(command.operatorId());
        step.setRowVersion(step.getRowVersion() + 1L);
        stepMapper.updateById(step);
    }

    private void updateProgress(
            ProductionOnboardingCommand command,
            String code,
            String status,
            BigDecimal percent,
            String blocker) {
        OnboardingProgressEntity progress =
                progressMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingProgressEntity>()
                                .eq(OnboardingProgressEntity::getTenantId, command.tenantId())
                                .eq(OnboardingProgressEntity::getTaskId, command.taskId())
                                .eq(OnboardingProgressEntity::getMilestoneCode, code)
                                .eq(OnboardingProgressEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (progress == null)
            throw new IllegalStateException("onboarding progress not found: " + code);
        LocalDateTime now = LocalDateTime.now();
        progress.setMilestoneStatus(status);
        progress.setProgressPercent(percent);
        progress.setBlockerReason(blocker);
        if ("IN_PROGRESS".equals(status) && progress.getStartedAt() == null)
            progress.setStartedAt(now);
        if ("DONE".equals(status)) progress.setCompletedAt(now);
        progress.setUpdatedAt(now);
        progress.setUpdatedBy(command.operatorId());
        progress.setRowVersion(progress.getRowVersion() + 1L);
        progressMapper.updateById(progress);
    }

    private OnboardingTaskEntity requireTask(ProductionOnboardingCommand command) {
        OnboardingTaskEntity task =
                taskMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTaskId, command.taskId())
                                .eq(OnboardingTaskEntity::getTenantId, command.tenantId())
                                .eq(OnboardingTaskEntity::getRelatedAppId, command.appId())
                                .eq(OnboardingTaskEntity::getTaskType, "PRODUCTION_ONLINE")
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (task == null)
            throw new IllegalArgumentException("production onboarding task not found");
        return task;
    }

    private OnboardingStepEntity requireStep(ProductionOnboardingCommand command, String code) {
        OnboardingStepEntity step =
                stepMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingStepEntity>()
                                .eq(OnboardingStepEntity::getTenantId, command.tenantId())
                                .eq(OnboardingStepEntity::getTaskId, command.taskId())
                                .eq(OnboardingStepEntity::getStepCode, code)
                                .eq(OnboardingStepEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (step == null) throw new IllegalStateException("onboarding step not found: " + code);
        return step;
    }

    private static void validate(ProductionOnboardingCommand command, String stepCode) {
        if (command == null
                || command.taskId() == null
                || command.tenantId() == null
                || command.workspaceId() == null
                || command.appId() == null
                || command.environmentId() == null
                || command.releaseId() == null) {
            throw new IllegalArgumentException("complete production onboarding scope is required");
        }
        if (!TRANSITIONS.containsKey(stepCode))
            throw new IllegalArgumentException("unsupported stepCode");
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("activity output cannot be serialized", exception);
        }
    }

    private static String safeReason(String reason) {
        if (reason == null || reason.isBlank()) return "production onboarding Saga failed";
        return reason.length() <= 255 ? reason : reason.substring(0, 255);
    }

    private record Transition(String nextStep, BigDecimal percent) {}
}
