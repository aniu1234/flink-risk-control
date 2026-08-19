package com.qinyadan.risk.control.tenant.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingCommand;
import com.qinyadan.risk.control.tenant.domain.ProductionOnboardingWorkflowGateway;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepMapper;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ProductionOnboardingWorkflowDispatcher {
    private static final int MAX_RETRIES = 5;
    private final OnboardingTaskMapper taskMapper;
    private final OnboardingStepMapper stepMapper;
    private final ProductionOnboardingWorkflowGateway workflowGateway;
    private final ObjectMapper objectMapper;

    public ProductionOnboardingWorkflowDispatcher(
            OnboardingTaskMapper taskMapper,
            OnboardingStepMapper stepMapper,
            ProductionOnboardingWorkflowGateway workflowGateway,
            ObjectMapper objectMapper) {
        this.taskMapper = taskMapper;
        this.stepMapper = stepMapper;
        this.workflowGateway = workflowGateway;
        this.objectMapper = objectMapper;
    }

    @Scheduled(fixedDelayString = "${riskflow.temporal.dispatcher.fixed-delay-ms:3000}")
    public void dispatchPending() {
        if (!workflowGateway.enabled()) return;
        List<OnboardingTaskEntity> tasks =
                taskMapper.selectList(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTaskType, "PRODUCTION_ONLINE")
                                .eq(OnboardingTaskEntity::getStatus, "IN_PROGRESS")
                                .eq(OnboardingTaskEntity::getCurrentStepCode, "START_WORKFLOW")
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE")
                                .orderByAsc(OnboardingTaskEntity::getUpdatedAt)
                                .last("LIMIT 20"));
        tasks.forEach(this::dispatchOne);
    }

    @Transactional
    public void dispatchOne(OnboardingTaskEntity task) {
        OnboardingStepEntity startStep =
                stepMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingStepEntity>()
                                .eq(OnboardingStepEntity::getTenantId, task.getTenantId())
                                .eq(OnboardingStepEntity::getTaskId, task.getTaskId())
                                .eq(OnboardingStepEntity::getStepCode, "START_WORKFLOW")
                                .eq(OnboardingStepEntity::getStepStatus, "RUNNING")
                                .eq(OnboardingStepEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (startStep == null) return;
        OnboardingStepEntity approval = requireStep(task, "APPROVAL");
        Map<String, String> input = readInput(approval.getExpectedInputJson());
        try {
            String workflowId =
                    workflowGateway.start(
                            new ProductionOnboardingCommand(
                                    task.getTaskId(),
                                    task.getTenantId(),
                                    input.get("workspaceId"),
                                    task.getRelatedAppId(),
                                    input.get("environmentId"),
                                    input.get("releaseId"),
                                    task.getReviewerUserId(),
                                    task.getRequestId(),
                                    task.getTraceId()));
            LocalDateTime now = LocalDateTime.now();
            startStep.setStepStatus("DONE");
            startStep.setActualOutputJson(writeOutput(workflowId));
            startStep.setDoneAt(now);
            updateStep(startStep, task.getReviewerUserId(), now);

            OnboardingStepEntity resourceStep = requireStep(task, "RESOURCE_ROUTING");
            resourceStep.setStepStatus("RUNNING");
            resourceStep.setStartAt(now);
            updateStep(resourceStep, task.getReviewerUserId(), now);

            task.setCurrentStepCode("RESOURCE_ROUTING");
            task.setCompletionPercent(new BigDecimal("30.00"));
            task.setUpdatedAt(now);
            task.setUpdatedBy(task.getReviewerUserId());
            task.setRowVersion(task.getRowVersion() + 1L);
            taskMapper.updateById(task);
        } catch (RuntimeException exception) {
            int retries = startStep.getRetryCount() == null ? 1 : startStep.getRetryCount() + 1;
            startStep.setRetryCount(retries);
            startStep.setBlockingReason(safeMessage(exception));
            LocalDateTime now = LocalDateTime.now();
            if (retries >= MAX_RETRIES) {
                startStep.setStepStatus("BLOCKED");
                task.setStatus("BLOCKED");
                task.setFailureReason(
                        "Temporal workflow start failed after " + retries + " attempts");
                task.setUpdatedAt(now);
                task.setUpdatedBy(task.getReviewerUserId());
                task.setRowVersion(task.getRowVersion() + 1L);
                taskMapper.updateById(task);
            }
            updateStep(startStep, task.getReviewerUserId(), now);
        }
    }

    private OnboardingStepEntity requireStep(OnboardingTaskEntity task, String code) {
        OnboardingStepEntity step =
                stepMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingStepEntity>()
                                .eq(OnboardingStepEntity::getTenantId, task.getTenantId())
                                .eq(OnboardingStepEntity::getTaskId, task.getTaskId())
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

    @SuppressWarnings("unchecked")
    private Map<String, String> readInput(String json) {
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("workflow input is invalid", exception);
        }
    }

    private String writeOutput(String workflowId) {
        try {
            return objectMapper.writeValueAsString(Map.of("workflowId", workflowId));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("workflow output cannot be serialized", exception);
        }
    }

    private static String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) return exception.getClass().getSimpleName();
        return message.length() <= 255 ? message : message.substring(0, 255);
    }
}
