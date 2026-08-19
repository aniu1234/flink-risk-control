package com.qinyadan.risk.control.tenant.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.tenant.api.CreateWorkspaceRequest;
import com.qinyadan.risk.control.tenant.api.WorkspaceView;
import com.qinyadan.risk.control.tenant.infrastructure.WorkspaceEntity;
import com.qinyadan.risk.control.tenant.infrastructure.WorkspaceMapper;
import com.qinyadan.risk.platform.id.RiskIds;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkspaceApplicationService {
    private final TenantApplicationService tenantApplicationService;
    private final WorkspaceMapper workspaceMapper;

    public WorkspaceApplicationService(
            TenantApplicationService tenantApplicationService, WorkspaceMapper workspaceMapper) {
        this.tenantApplicationService = tenantApplicationService;
        this.workspaceMapper = workspaceMapper;
    }

    @Transactional
    public WorkspaceView create(
            String tenantId,
            CreateWorkspaceRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        tenantApplicationService.get(tenantId);
        validate(request);

        WorkspaceEntity entity = new WorkspaceEntity();
        entity.setWorkspaceId(RiskIds.workspaceId());
        entity.setTenantId(tenantId);
        entity.setWorkspaceCode(request.getWorkspaceCode().trim());
        entity.setWorkspaceName(request.getWorkspaceName().trim());
        entity.setDescription(request.getDescription());
        entity.setOwnerMemberId(request.getOwnerMemberId());
        entity.setMaxMembers(defaultInt(request.getMaxMembers(), 200));
        entity.setMaxApps(defaultInt(request.getMaxApps(), 50));
        entity.setDefaultWorkspace(Boolean.TRUE.equals(request.getDefaultWorkspace()));
        entity.setIsolated(Boolean.TRUE.equals(request.getIsolated()));
        entity.setStatus("ACTIVE");
        entity.setRowStatus("ACTIVE");
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(entity.getCreatedAt());
        entity.setCreatedBy(operatorId);
        entity.setUpdatedBy(operatorId);
        entity.setRowVersion(1L);
        entity.setRequestId(requestId);
        entity.setTraceId(traceId);
        entity.setSourceRequestId(requestId);

        workspaceMapper.insert(entity);
        return toView(entity);
    }

    @Transactional(readOnly = true)
    public WorkspaceView get(String tenantId, String workspaceId) {
        WorkspaceEntity entity =
                workspaceMapper.selectOne(
                        new LambdaQueryWrapper<WorkspaceEntity>()
                                .eq(WorkspaceEntity::getTenantId, tenantId)
                                .eq(WorkspaceEntity::getWorkspaceId, workspaceId)
                                .eq(WorkspaceEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (entity == null) {
            throw new IllegalArgumentException(
                    "workspace not found in tenant scope: " + workspaceId);
        }
        return toView(entity);
    }

    @Transactional(readOnly = true)
    public List<WorkspaceView> list(String tenantId) {
        tenantApplicationService.get(tenantId);
        return workspaceMapper
                .selectList(
                        new LambdaQueryWrapper<WorkspaceEntity>()
                                .eq(WorkspaceEntity::getTenantId, tenantId)
                                .eq(WorkspaceEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(WorkspaceEntity::getDefaultWorkspace)
                                .orderByAsc(WorkspaceEntity::getCreatedAt))
                .stream()
                .map(WorkspaceApplicationService::toView)
                .toList();
    }

    private static void validate(CreateWorkspaceRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("request must not be null");
        }
        require(request.getWorkspaceCode(), "workspaceCode");
        if (!request.getWorkspaceCode().matches("[a-z0-9][a-z0-9_-]{2,63}")) {
            throw new IllegalArgumentException(
                    "workspaceCode must contain lowercase letters, digits, '_' or '-'");
        }
        require(request.getWorkspaceName(), "workspaceName");
        if (request.getMaxMembers() != null && request.getMaxMembers() <= 0) {
            throw new IllegalArgumentException("maxMembers must be positive");
        }
        if (request.getMaxApps() != null && request.getMaxApps() <= 0) {
            throw new IllegalArgumentException("maxApps must be positive");
        }
    }

    private static void require(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }

    private static int defaultInt(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    private static WorkspaceView toView(WorkspaceEntity entity) {
        return new WorkspaceView(
                entity.getWorkspaceId(),
                entity.getTenantId(),
                entity.getWorkspaceCode(),
                entity.getWorkspaceName(),
                entity.getDescription(),
                entity.getOwnerMemberId(),
                entity.getMaxMembers(),
                entity.getMaxApps(),
                entity.getDefaultWorkspace(),
                entity.getIsolated(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
