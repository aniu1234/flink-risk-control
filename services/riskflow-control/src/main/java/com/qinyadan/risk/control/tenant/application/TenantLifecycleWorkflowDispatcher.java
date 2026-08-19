package com.qinyadan.risk.control.tenant.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleCommand;
import com.qinyadan.risk.control.tenant.domain.TenantLifecycleWorkflowGateway;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepMapper;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TenantLifecycleWorkflowDispatcher {
    private static final TypeReference<Map<String, String>> INPUT_TYPE = new TypeReference<>() {};
    private final OnboardingTaskMapper taskMapper;
    private final OnboardingStepMapper stepMapper;
    private final TenantLifecycleWorkflowGateway workflowGateway;
    private final ObjectMapper objectMapper;

    @Scheduled(
            fixedDelayString =
                    "${riskflow.temporal.tenant-lifecycle.dispatcher.fixed-delay-ms:3000}")
    public void dispatch() {
        if (!workflowGateway.enabled()) return;
        List<OnboardingTaskEntity> tasks =
                taskMapper.selectList(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTaskType, "TENANT_LIFECYCLE")
                                .eq(OnboardingTaskEntity::getStatus, "IN_PROGRESS")
                                .eq(OnboardingTaskEntity::getCurrentStepCode, "START_WORKFLOW")
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE")
                                .orderByAsc(OnboardingTaskEntity::getCreatedAt)
                                .last("LIMIT 20"));
        tasks.forEach(this::dispatchOne);
    }

    private void dispatchOne(OnboardingTaskEntity task) {
        OnboardingStepEntity start = requireStep(task, "START_WORKFLOW");
        Map<String, String> input = input(start.getExpectedInputJson());
        TenantLifecycleCommand command =
                new TenantLifecycleCommand(
                        task.getTaskId(),
                        task.getTenantId(),
                        input.get("operation"),
                        input.get("sourceStatus"),
                        input.get("targetStatus"),
                        emptyToNull(input.get("sourceTaskId")),
                        emptyToNull(input.get("reason")),
                        task.getOwnerUserId(),
                        task.getRequestId(),
                        task.getTraceId());
        String workflowId = workflowGateway.start(command);
        LocalDateTime now = LocalDateTime.now();
        start.setStepStatus("DONE");
        start.setActualOutputJson(json(Map.of("workflowId", workflowId)));
        start.setDoneAt(now);
        start.setUpdatedAt(now);
        start.setUpdatedBy(task.getOwnerUserId());
        stepMapper.updateById(start);
        OnboardingStepEntity next =
                stepMapper
                        .selectList(
                                new LambdaQueryWrapper<OnboardingStepEntity>()
                                        .eq(OnboardingStepEntity::getTaskId, task.getTaskId())
                                        .eq(OnboardingStepEntity::getTenantId, task.getTenantId())
                                        .eq(OnboardingStepEntity::getStepStatus, "PENDING")
                                        .eq(OnboardingStepEntity::getRowStatus, "ACTIVE")
                                        .orderByAsc(OnboardingStepEntity::getCreatedAt)
                                        .last("LIMIT 1"))
                        .stream()
                        .findFirst()
                        .orElseThrow();
        next.setStepStatus("RUNNING");
        next.setStartAt(now);
        next.setUpdatedAt(now);
        next.setUpdatedBy(task.getOwnerUserId());
        stepMapper.updateById(next);
        task.setCurrentStepCode(next.getStepCode());
        task.setCompletionPercent(new java.math.BigDecimal("25.00"));
        task.setUpdatedAt(now);
        task.setUpdatedBy(task.getOwnerUserId());
        taskMapper.updateById(task);
    }

    private OnboardingStepEntity requireStep(OnboardingTaskEntity task, String code) {
        OnboardingStepEntity step =
                stepMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingStepEntity>()
                                .eq(OnboardingStepEntity::getTaskId, task.getTaskId())
                                .eq(OnboardingStepEntity::getTenantId, task.getTenantId())
                                .eq(OnboardingStepEntity::getStepCode, code)
                                .eq(OnboardingStepEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (step == null)
            throw new IllegalStateException("lifecycle start step not found: " + task.getTaskId());
        return step;
    }

    private Map<String, String> input(String value) {
        try {
            return objectMapper.readValue(value, INPUT_TYPE);
        } catch (Exception exception) {
            throw new IllegalStateException("invalid lifecycle task input", exception);
        }
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("cannot serialize workflow result", exception);
        }
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
