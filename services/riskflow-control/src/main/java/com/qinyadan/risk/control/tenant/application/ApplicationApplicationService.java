package com.qinyadan.risk.control.tenant.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.tenant.api.ApplicationView;
import com.qinyadan.risk.control.tenant.api.CreateApplicationRequest;
import com.qinyadan.risk.control.tenant.infrastructure.ApplicationEntity;
import com.qinyadan.risk.control.tenant.infrastructure.ApplicationMapper;
import com.qinyadan.risk.platform.id.RiskIds;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplicationApplicationService {
    private final WorkspaceApplicationService workspaceApplicationService;
    private final ApplicationMapper applicationMapper;

    public ApplicationApplicationService(
            WorkspaceApplicationService workspaceApplicationService,
            ApplicationMapper applicationMapper) {
        this.workspaceApplicationService = workspaceApplicationService;
        this.applicationMapper = applicationMapper;
    }

    @Transactional
    public ApplicationView create(
            String tenantId,
            String workspaceId,
            CreateApplicationRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        workspaceApplicationService.get(tenantId, workspaceId);
        validate(request);

        ApplicationEntity entity = new ApplicationEntity();
        entity.setAppId(RiskIds.appId());
        entity.setTenantId(tenantId);
        entity.setWorkspaceId(workspaceId);
        entity.setAppCode(request.appCode().trim());
        entity.setAppName(request.appName().trim());
        entity.setAppType(defaultValue(request.appType(), "GENERAL"));
        entity.setTimezone(defaultValue(request.timezone(), "Asia/Shanghai"));
        entity.setDefaultSubjectType(request.defaultSubjectType());
        entity.setIndustry(request.industry());
        entity.setSandbox(Boolean.TRUE.equals(request.sandbox()));
        entity.setDemo(Boolean.TRUE.equals(request.demo()));
        entity.setDeprecated(false);
        entity.setServiceOwnerUserId(request.serviceOwnerUserId());
        entity.setSecurityOwnerUserId(request.securityOwnerUserId());
        entity.setContactEmail(request.contactEmail());
        entity.setContactPhone(request.contactPhone());
        entity.setDataRetentionDays(
                request.dataRetentionDays() == null ? 90 : request.dataRetentionDays());
        entity.setStatus("DRAFT");
        entity.setRowStatus("ACTIVE");
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(entity.getCreatedAt());
        entity.setCreatedBy(operatorId);
        entity.setUpdatedBy(operatorId);
        entity.setRowVersion(1L);
        entity.setRequestId(requestId);
        entity.setTraceId(traceId);
        entity.setSourceRequestId(requestId);

        applicationMapper.insert(entity);
        return toView(entity);
    }

    @Transactional(readOnly = true)
    public ApplicationView get(String tenantId, String workspaceId, String appId) {
        ApplicationEntity entity =
                applicationMapper.selectOne(
                        new LambdaQueryWrapper<ApplicationEntity>()
                                .eq(ApplicationEntity::getTenantId, tenantId)
                                .eq(ApplicationEntity::getWorkspaceId, workspaceId)
                                .eq(ApplicationEntity::getAppId, appId)
                                .eq(ApplicationEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (entity == null) {
            throw new IllegalArgumentException(
                    "application not found in tenant workspace scope: " + appId);
        }
        return toView(entity);
    }

    @Transactional(readOnly = true)
    public List<ApplicationView> list(String tenantId, String workspaceId) {
        workspaceApplicationService.get(tenantId, workspaceId);
        return applicationMapper
                .selectList(
                        new LambdaQueryWrapper<ApplicationEntity>()
                                .eq(ApplicationEntity::getTenantId, tenantId)
                                .eq(ApplicationEntity::getWorkspaceId, workspaceId)
                                .eq(ApplicationEntity::getRowStatus, "ACTIVE")
                                .orderByAsc(ApplicationEntity::getCreatedAt))
                .stream()
                .map(ApplicationApplicationService::toView)
                .toList();
    }

    private static void validate(CreateApplicationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("request must not be null");
        }
        require(request.appCode(), "appCode");
        if (!request.appCode().matches("[a-z0-9][a-z0-9_-]{2,63}")) {
            throw new IllegalArgumentException(
                    "appCode must contain lowercase letters, digits, '_' or '-'");
        }
        require(request.appName(), "appName");
        if (request.dataRetentionDays() != null && request.dataRetentionDays() <= 0) {
            throw new IllegalArgumentException("dataRetentionDays must be positive");
        }
    }

    private static void require(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }

    private static String defaultValue(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private static ApplicationView toView(ApplicationEntity entity) {
        return new ApplicationView(
                entity.getAppId(),
                entity.getTenantId(),
                entity.getWorkspaceId(),
                entity.getAppCode(),
                entity.getAppName(),
                entity.getAppType(),
                entity.getTimezone(),
                entity.getDefaultSubjectType(),
                entity.getIndustry(),
                entity.getSandbox(),
                entity.getDemo(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
