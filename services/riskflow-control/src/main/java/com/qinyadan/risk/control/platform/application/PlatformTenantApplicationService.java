package com.qinyadan.risk.control.platform.application;

import com.qinyadan.risk.control.platform.api.PlatformTenantLifecycleRequest;
import com.qinyadan.risk.control.platform.api.PlatformTenantLifecycleView;
import com.qinyadan.risk.control.platform.api.PlatformTenantPageView;
import com.qinyadan.risk.control.platform.api.PlatformTenantView;
import com.qinyadan.risk.control.platform.infrastructure.PlatformTenantMapper;
import com.qinyadan.risk.control.platform.infrastructure.PlatformTenantRecord;
import com.qinyadan.risk.control.tenant.api.CreateTenantLifecycleRequest;
import com.qinyadan.risk.control.tenant.api.CreateTenantRequest;
import com.qinyadan.risk.control.tenant.api.TenantLifecycleTaskView;
import com.qinyadan.risk.control.tenant.api.TenantView;
import com.qinyadan.risk.control.tenant.application.TenantApplicationService;
import com.qinyadan.risk.control.tenant.application.TenantLifecycleApplicationService;
import com.qinyadan.risk.platform.context.TenantContext;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PlatformTenantApplicationService {
    private static final Set<String> STATUSES =
            Set.of("PENDING", "TRIAL", "ACTIVE", "PAUSED", "SUSPENDED", "RESTRICTED", "CLOSED");
    private final PlatformTenantMapper tenantMapper;
    private final TenantApplicationService tenantApplicationService;
    private final TenantLifecycleApplicationService lifecycleApplicationService;

    @Transactional(readOnly = true)
    public PlatformTenantPageView list(String keyword, String status, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safePageSize = Math.min(100, Math.max(10, pageSize));
        String safeKeyword = normalize(keyword);
        String safeStatus = normalizeStatus(status);
        int offset = (safePage - 1) * safePageSize;
        Map<String, Long> counts = new LinkedHashMap<>();
        STATUSES.forEach(value -> counts.put(value, 0L));
        tenantMapper.countByStatus().forEach(item -> counts.put(item.getStatus(), item.getTotal()));
        return new PlatformTenantPageView(
                tenantMapper.selectPage(safeKeyword, safeStatus, offset, safePageSize).stream()
                        .map(this::view)
                        .toList(),
                tenantMapper.count(safeKeyword, safeStatus),
                safePage,
                safePageSize,
                counts);
    }

    @Transactional(readOnly = true)
    public PlatformTenantView get(String tenantId) {
        PlatformTenantRecord record = tenantMapper.selectDetail(required(tenantId, "tenantId"));
        if (record == null) throw new IllegalArgumentException("tenant not found: " + tenantId);
        return view(record);
    }

    @Transactional
    public PlatformTenantView create(
            CreateTenantRequest request, TenantContext actor, String requestId, String traceId) {
        if (actor == null) throw new IllegalArgumentException("trusted platform actor is required");
        TenantView created =
                tenantApplicationService.create(
                        request,
                        actor.getSubjectId(),
                        required(requestId, "X-Request-Id"),
                        traceId);
        return get(created.getTenantId());
    }

    @Transactional
    public PlatformTenantLifecycleView lifecycle(
            String tenantId,
            PlatformTenantLifecycleRequest request,
            TenantContext actor,
            String requestId,
            String traceId) {
        if (request == null) throw new IllegalArgumentException("request must not be null");
        TenantLifecycleTaskView task =
                lifecycleApplicationService.createForPlatform(
                        required(tenantId, "tenantId"),
                        new CreateTenantLifecycleRequest(request.operation(), request.reason()),
                        actor,
                        required(requestId, "X-Request-Id"),
                        traceId);
        return new PlatformTenantLifecycleView(
                task.taskId(),
                task.tenantId(),
                task.operation(),
                task.sourceStatus(),
                task.targetStatus(),
                task.status(),
                task.currentStepCode(),
                task.createdAt());
    }

    private PlatformTenantView view(PlatformTenantRecord item) {
        return new PlatformTenantView(
                item.getTenantId(),
                item.getTenantCode(),
                item.getTenantName(),
                item.getDisplayName(),
                item.getTenantType(),
                item.getTenantTier(),
                item.getIsolationLevel(),
                item.getStatus(),
                item.getIndustry(),
                item.getRegion(),
                item.getTimezone(),
                item.getContactName(),
                item.getContactEmail(),
                item.getContactPhone(),
                item.getWorkspaceCount(),
                item.getApplicationCount(),
                item.getEnvironmentCount(),
                item.getMemberCount(),
                item.getTrialEndAt(),
                item.getActivatedAt(),
                item.getCreatedAt(),
                item.getUpdatedAt());
    }

    private String normalizeStatus(String status) {
        String value = normalize(status);
        if (value == null) return null;
        value = value.toUpperCase();
        if (!STATUSES.contains(value))
            throw new IllegalArgumentException("unsupported tenant status: " + status);
        return value;
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String required(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }
}
