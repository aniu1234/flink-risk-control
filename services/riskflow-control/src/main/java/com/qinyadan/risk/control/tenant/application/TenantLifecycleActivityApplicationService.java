package com.qinyadan.risk.control.tenant.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleActivityResult;
import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleCommand;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepMapper;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskMapper;
import com.qinyadan.risk.control.tenant.infrastructure.TenantLifecycleResourceAdapter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TenantLifecycleActivityApplicationService {
    private final OnboardingTaskMapper taskMapper;
    private final OnboardingStepMapper stepMapper;
    private final TenantLifecycleResourceAdapter resourceAdapter;
    private final ObjectMapper objectMapper;

    @Transactional
    public TenantLifecycleActivityResult execute(
            String taskId, String stepCode, TenantLifecycleCommand command) {
        OnboardingTaskEntity task = requireTask(taskId, command);
        OnboardingStepEntity step = requireStep(taskId, command.tenantId(), stepCode);
        if ("DONE".equals(step.getStepStatus())) {
            return new TenantLifecycleActivityResult(
                    taskId, stepCode, "DONE", 0, step.getActualOutputJson());
        }
        long affected = resourceAdapter.execute(stepCode, command);
        LocalDateTime now = LocalDateTime.now();
        step.setStepStatus("DONE");
        step.setActualOutputJson(json(Map.of("affectedResources", affected)));
        step.setDoneAt(now);
        step.setUpdatedAt(now);
        step.setUpdatedBy(command.operatorId());
        stepMapper.updateById(step);

        List<OnboardingStepEntity> steps = steps(taskId, command.tenantId());
        OnboardingStepEntity next =
                steps.stream()
                        .filter(value -> "PENDING".equals(value.getStepStatus()))
                        .findFirst()
                        .orElse(null);
        long completed =
                steps.stream().filter(value -> "DONE".equals(value.getStepStatus())).count();
        task.setCompletionPercent(
                BigDecimal.valueOf(completed * 100.0 / steps.size())
                        .setScale(2, java.math.RoundingMode.HALF_UP));
        task.setUpdatedAt(now);
        task.setUpdatedBy(command.operatorId());
        if (next == null) {
            task.setStatus("DONE");
            task.setCurrentStepCode("DONE");
            task.setCompletionPercent(new BigDecimal("100.00"));
        } else {
            next.setStepStatus("RUNNING");
            next.setStartAt(now);
            next.setUpdatedAt(now);
            next.setUpdatedBy(command.operatorId());
            stepMapper.updateById(next);
            task.setCurrentStepCode(next.getStepCode());
        }
        taskMapper.updateById(task);
        return new TenantLifecycleActivityResult(
                taskId, stepCode, "DONE", affected, step.getActualOutputJson());
    }

    @Transactional
    public void compensate(String taskId, String stepCode, TenantLifecycleCommand command) {
        requireTask(taskId, command);
        OnboardingStepEntity step = requireStep(taskId, command.tenantId(), stepCode);
        resourceAdapter.compensate(stepCode, command);
        step.setStepStatus("COMPENSATED");
        step.setActualOutputJson(json(Map.of("compensated", true)));
        step.setUpdatedAt(LocalDateTime.now());
        step.setUpdatedBy(command.operatorId());
        stepMapper.updateById(step);
    }

    @Transactional
    public void fail(String taskId, TenantLifecycleCommand command, String reason) {
        OnboardingTaskEntity task = requireTask(taskId, command);
        task.setStatus("FAILED");
        task.setUpdatedAt(LocalDateTime.now());
        task.setUpdatedBy(command.operatorId());
        taskMapper.updateById(task);
        OnboardingStepEntity current =
                requireStep(taskId, command.tenantId(), task.getCurrentStepCode());
        current.setStepStatus("FAILED");
        current.setBlockingReason(reason);
        current.setRetryCount((current.getRetryCount() == null ? 0 : current.getRetryCount()) + 1);
        current.setUpdatedAt(LocalDateTime.now());
        current.setUpdatedBy(command.operatorId());
        stepMapper.updateById(current);
    }

    private OnboardingTaskEntity requireTask(String taskId, TenantLifecycleCommand command) {
        if (!taskId.equals(command.taskId()))
            throw new IllegalArgumentException("lifecycle task id mismatch");
        OnboardingTaskEntity task =
                taskMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTaskId, taskId)
                                .eq(OnboardingTaskEntity::getTenantId, command.tenantId())
                                .eq(OnboardingTaskEntity::getTaskType, "TENANT_LIFECYCLE")
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (task == null)
            throw new IllegalArgumentException("tenant lifecycle task not found: " + taskId);
        return task;
    }

    private OnboardingStepEntity requireStep(String taskId, String tenantId, String stepCode) {
        OnboardingStepEntity step =
                stepMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingStepEntity>()
                                .eq(OnboardingStepEntity::getTaskId, taskId)
                                .eq(OnboardingStepEntity::getTenantId, tenantId)
                                .eq(OnboardingStepEntity::getStepCode, stepCode)
                                .eq(OnboardingStepEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (step == null)
            throw new IllegalArgumentException("tenant lifecycle step not found: " + stepCode);
        return step;
    }

    private List<OnboardingStepEntity> steps(String taskId, String tenantId) {
        return stepMapper.selectList(
                new LambdaQueryWrapper<OnboardingStepEntity>()
                        .eq(OnboardingStepEntity::getTaskId, taskId)
                        .eq(OnboardingStepEntity::getTenantId, tenantId)
                        .eq(OnboardingStepEntity::getRowStatus, "ACTIVE")
                        .orderByAsc(OnboardingStepEntity::getCreatedAt));
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("cannot serialize lifecycle result", exception);
        }
    }
}
