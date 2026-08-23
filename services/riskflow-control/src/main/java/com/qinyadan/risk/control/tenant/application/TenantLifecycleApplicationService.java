package com.qinyadan.risk.control.tenant.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.audit.application.AuditCommand;
import com.qinyadan.risk.control.audit.application.AuditLogWriter;
import com.qinyadan.risk.control.tenant.api.CreateTenantLifecycleRequest;
import com.qinyadan.risk.control.tenant.api.TenantLifecycleTaskView;
import com.qinyadan.risk.control.tenant.domain.TenantLifecycleStateMachine;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingStepMapper;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskEntity;
import com.qinyadan.risk.control.tenant.infrastructure.OnboardingTaskMapper;
import com.qinyadan.risk.control.tenant.infrastructure.TenantEntity;
import com.qinyadan.risk.control.tenant.infrastructure.TenantLifecycleResourceSnapshotEntity;
import com.qinyadan.risk.control.tenant.infrastructure.TenantLifecycleResourceSnapshotMapper;
import com.qinyadan.risk.control.tenant.infrastructure.TenantMapper;
import com.qinyadan.risk.platform.context.PlatformContext;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.id.RiskIds;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TenantLifecycleApplicationService {
    private static final String TASK_TYPE = "TENANT_LIFECYCLE";
    private static final TypeReference<Map<String, String>> INPUT_TYPE = new TypeReference<>() {};

    private final TenantMapper tenantMapper;
    private final OnboardingTaskMapper taskMapper;
    private final OnboardingStepMapper stepMapper;
    private final TenantLifecycleResourceSnapshotMapper snapshotMapper;
    private final ObjectMapper objectMapper;
    private final AuditLogWriter auditLogWriter;

    @Transactional
    public TenantLifecycleTaskView create(
            String tenantId,
            CreateTenantLifecycleRequest request,
            TenantContext context,
            String requestId,
            String traceId) {
        requireScope(tenantId, context);
        return createInternal(tenantId, request, context, null, requestId, traceId);
    }

    @Transactional
    public TenantLifecycleTaskView createForPlatform(
            String tenantId,
            CreateTenantLifecycleRequest request,
            PlatformContext actorContext,
            String requestId,
            String traceId) {
        if (actorContext == null)
            throw new IllegalArgumentException("trusted platform actor is required");
        return createInternal(tenantId, request, null, actorContext, requestId, traceId);
    }

    private TenantLifecycleTaskView createInternal(
            String tenantId,
            CreateTenantLifecycleRequest request,
            TenantContext tenantContext,
            PlatformContext platformContext,
            String requestId,
            String traceId) {
        String effectiveRequestId = required(requestId, "X-Request-ID");
        String operation = required(request.operation(), "operation").toUpperCase();
        String reason = required(request.reason(), "reason");
        OnboardingTaskEntity duplicate =
                taskMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTenantId, tenantId)
                                .eq(OnboardingTaskEntity::getTaskType, TASK_TYPE)
                                .eq(OnboardingTaskEntity::getSourceRequestId, effectiveRequestId)
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (duplicate != null) return view(duplicate);

        TenantEntity tenant =
                tenantMapper.selectOne(
                        new LambdaQueryWrapper<TenantEntity>()
                                .eq(TenantEntity::getTenantId, tenantId)
                                .eq(TenantEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (tenant == null) throw new IllegalArgumentException("tenant not found: " + tenantId);
        String targetStatus =
                platformContext == null
                        ? TenantLifecycleStateMachine.requireTenantTarget(
                                operation, tenant.getStatus())
                        : TenantLifecycleStateMachine.requirePlatformTarget(
                                operation, tenant.getStatus());
        Long activeTasks =
                taskMapper.selectCount(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTenantId, tenantId)
                                .eq(OnboardingTaskEntity::getTaskType, TASK_TYPE)
                                .in(
                                        OnboardingTaskEntity::getStatus,
                                        List.of("PENDING", "IN_PROGRESS"))
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE"));
        if (activeTasks != null && activeTasks > 0) {
            throw new IllegalStateException("tenant has an active lifecycle task");
        }

        String sourceTaskId = null;
        if ("RESUME".equals(operation)) {
            sourceTaskId = findRestoreSourceTask(tenantId);
            if (sourceTaskId == null && !"RESTRICTED".equals(tenant.getStatus())) {
                throw new IllegalStateException("tenant has no lifecycle snapshot to restore");
            }
        } else if ("SUSPEND".equals(operation) && "PAUSED".equals(tenant.getStatus())) {
            sourceTaskId = findRestoreSourceTask(tenantId);
            if (sourceTaskId == null)
                throw new IllegalStateException("paused tenant has no lifecycle snapshot");
        }
        String operatorId =
                platformContext == null
                        ? tenantContext.getSubjectId()
                        : platformContext.subjectId();
        LocalDateTime now = LocalDateTime.now();
        OnboardingTaskEntity task = new OnboardingTaskEntity();
        task.setTaskId(RiskIds.onboardingTaskId());
        task.setTenantId(tenantId);
        task.setTaskType(TASK_TYPE);
        task.setStatus("IN_PROGRESS");
        task.setOwnerUserId(operatorId);
        task.setCurrentStepCode("START_WORKFLOW");
        task.setCompletionPercent(new BigDecimal("5.00"));
        task.setRowStatus("ACTIVE");
        task.setCreatedAt(now);
        task.setCreatedBy(operatorId);
        task.setUpdatedAt(now);
        task.setUpdatedBy(operatorId);
        task.setRowVersion(1L);
        task.setRequestId(effectiveRequestId);
        task.setTraceId(traceId);
        task.setSourceRequestId(effectiveRequestId);
        taskMapper.insert(task);

        Map<String, String> input =
                Map.of(
                        "operation", operation,
                        "sourceStatus", tenant.getStatus(),
                        "targetStatus", targetStatus,
                        "sourceTaskId", sourceTaskId == null ? "" : sourceTaskId,
                        "reason", reason);
        List<StepDefinition> definitions = definitions(operation);
        for (int index = 0; index < definitions.size(); index++) {
            StepDefinition definition = definitions.get(index);
            OnboardingStepEntity step = new OnboardingStepEntity();
            step.setStepId(RiskIds.onboardingStepId());
            step.setTenantId(tenantId);
            step.setTaskId(task.getTaskId());
            step.setStepCode(definition.code());
            step.setStepName(definition.name());
            step.setStepStatus(index == 0 ? "RUNNING" : "PENDING");
            step.setStepExecutor(definition.executor());
            step.setExpectedInputJson(json(input));
            step.setStartAt(index == 0 ? now : null);
            step.setRetryCount(0);
            step.setRowStatus("ACTIVE");
            step.setCreatedAt(now.plusNanos(index));
            step.setCreatedBy(operatorId);
            step.setUpdatedAt(now);
            step.setUpdatedBy(operatorId);
            step.setRowVersion(1L);
            step.setRequestId(effectiveRequestId);
            step.setTraceId(traceId);
            stepMapper.insert(step);
        }

        auditLogWriter.requireNotProcessed(
                tenantId, "TENANT_LIFECYCLE_" + operation, effectiveRequestId);
        String operationCode = "TENANT_LIFECYCLE_" + operation;
        String requestUri = "/api/v1/tenants/" + tenantId + "/lifecycle-tasks";
        String beforeState = json(Map.of("status", tenant.getStatus()));
        String afterState = json(Map.of("status", targetStatus, "taskId", task.getTaskId()));
        AuditCommand auditCommand =
                platformContext == null
                        ? new AuditCommand(
                                tenantContext,
                                "TENANT",
                                tenantId,
                                operationCode,
                                "POST",
                                requestUri,
                                202,
                                reason,
                                beforeState,
                                afterState,
                                effectiveRequestId,
                                traceId)
                        : AuditCommand.forPlatform(
                                platformContext,
                                tenantId,
                                "TENANT",
                                tenantId,
                                operationCode,
                                "POST",
                                "/api/v1/platform/tenants/" + tenantId + "/lifecycle-tasks",
                                202,
                                reason,
                                beforeState,
                                afterState,
                                effectiveRequestId,
                                traceId);
        auditLogWriter.recordSuccess(auditCommand);
        return view(task);
    }

    public List<TenantLifecycleTaskView> list(String tenantId, TenantContext context) {
        requireScope(tenantId, context);
        return taskMapper
                .selectList(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTenantId, tenantId)
                                .eq(OnboardingTaskEntity::getTaskType, TASK_TYPE)
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(OnboardingTaskEntity::getCreatedAt))
                .stream()
                .map(this::view)
                .toList();
    }

    public TenantLifecycleTaskView get(String tenantId, String taskId, TenantContext context) {
        requireScope(tenantId, context);
        OnboardingTaskEntity task = requireTask(tenantId, taskId);
        return view(task);
    }

    private String findRestoreSourceTask(String tenantId) {
        TenantLifecycleResourceSnapshotEntity snapshot =
                snapshotMapper.selectOne(
                        new LambdaQueryWrapper<TenantLifecycleResourceSnapshotEntity>()
                                .eq(TenantLifecycleResourceSnapshotEntity::getTenantId, tenantId)
                                .eq(TenantLifecycleResourceSnapshotEntity::getRowStatus, "ACTIVE")
                                .isNull(TenantLifecycleResourceSnapshotEntity::getRestoredAt)
                                .orderByDesc(TenantLifecycleResourceSnapshotEntity::getCreatedAt)
                                .last("LIMIT 1"));
        return snapshot == null ? null : snapshot.getTaskId();
    }

    private OnboardingTaskEntity requireTask(String tenantId, String taskId) {
        OnboardingTaskEntity task =
                taskMapper.selectOne(
                        new LambdaQueryWrapper<OnboardingTaskEntity>()
                                .eq(OnboardingTaskEntity::getTenantId, tenantId)
                                .eq(OnboardingTaskEntity::getTaskId, taskId)
                                .eq(OnboardingTaskEntity::getTaskType, TASK_TYPE)
                                .eq(OnboardingTaskEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (task == null)
            throw new IllegalArgumentException("tenant lifecycle task not found: " + taskId);
        return task;
    }

    private TenantLifecycleTaskView view(OnboardingTaskEntity task) {
        List<OnboardingStepEntity> steps =
                stepMapper.selectList(
                        new LambdaQueryWrapper<OnboardingStepEntity>()
                                .eq(OnboardingStepEntity::getTenantId, task.getTenantId())
                                .eq(OnboardingStepEntity::getTaskId, task.getTaskId())
                                .eq(OnboardingStepEntity::getRowStatus, "ACTIVE")
                                .orderByAsc(OnboardingStepEntity::getCreatedAt));
        Map<String, String> input =
                steps.isEmpty() ? Map.of() : input(steps.get(0).getExpectedInputJson());
        String failure =
                steps.stream()
                        .map(OnboardingStepEntity::getBlockingReason)
                        .filter(value -> value != null && !value.isBlank())
                        .findFirst()
                        .orElse(null);
        List<TenantLifecycleTaskView.StepView> stepViews =
                steps.stream()
                        .map(
                                step ->
                                        new TenantLifecycleTaskView.StepView(
                                                step.getStepCode(),
                                                step.getStepName(),
                                                step.getStepStatus(),
                                                step.getStepExecutor(),
                                                step.getRetryCount(),
                                                step.getBlockingReason(),
                                                step.getStartAt(),
                                                step.getDoneAt()))
                        .toList();
        return new TenantLifecycleTaskView(
                task.getTaskId(),
                task.getTenantId(),
                input.get("operation"),
                input.get("sourceStatus"),
                input.get("targetStatus"),
                emptyToNull(input.get("sourceTaskId")),
                emptyToNull(input.get("reason")),
                task.getStatus(),
                task.getCurrentStepCode(),
                failure,
                task.getCompletionPercent(),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                stepViews);
    }

    private List<StepDefinition> definitions(String operation) {
        List<StepDefinition> steps = new ArrayList<>();
        steps.add(new StepDefinition("START_WORKFLOW", "启动生命周期工作流", "CONTROL_PLANE"));
        if ("RESUME".equals(operation)) {
            steps.add(new StepDefinition("RESTORE_CREDENTIALS", "恢复凭证", "TEMPORAL_ACTIVITY"));
            steps.add(new StepDefinition("RESTORE_ENVIRONMENTS", "恢复环境", "TEMPORAL_ACTIVITY"));
        } else {
            steps.add(new StepDefinition("FREEZE_ENVIRONMENTS", "冻结环境", "TEMPORAL_ACTIVITY"));
            steps.add(new StepDefinition("SUSPEND_CREDENTIALS", "停用凭证", "TEMPORAL_ACTIVITY"));
        }
        steps.add(new StepDefinition("COMMIT_TENANT_STATUS", "提交租户状态", "TEMPORAL_ACTIVITY"));
        return steps;
    }

    private void requireScope(String tenantId, TenantContext context) {
        if (context == null || !tenantId.equals(context.getTenantId())) {
            throw new IllegalArgumentException("tenant scope mismatch");
        }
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
            throw new IllegalStateException("cannot serialize lifecycle task", exception);
        }
    }

    private String required(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private record StepDefinition(String code, String name, String executor) {}
}
