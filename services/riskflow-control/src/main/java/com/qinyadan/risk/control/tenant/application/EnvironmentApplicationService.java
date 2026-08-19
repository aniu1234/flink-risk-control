package com.qinyadan.risk.control.tenant.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.tenant.api.CreateEnvironmentRequest;
import com.qinyadan.risk.control.tenant.api.EnvironmentView;
import com.qinyadan.risk.control.tenant.infrastructure.EnvironmentEntity;
import com.qinyadan.risk.control.tenant.infrastructure.EnvironmentMapper;
import com.qinyadan.risk.control.tenant.infrastructure.ManagedDataChannelProvisioner;
import com.qinyadan.risk.platform.id.RiskIds;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EnvironmentApplicationService {
    private final ApplicationApplicationService applicationApplicationService;
    private final EnvironmentMapper environmentMapper;
    private final ManagedDataChannelProvisioner managedDataChannelProvisioner;

    public EnvironmentApplicationService(
            ApplicationApplicationService applicationApplicationService,
            EnvironmentMapper environmentMapper,
            ManagedDataChannelProvisioner managedDataChannelProvisioner) {
        this.applicationApplicationService = applicationApplicationService;
        this.environmentMapper = environmentMapper;
        this.managedDataChannelProvisioner = managedDataChannelProvisioner;
    }

    @Transactional
    public EnvironmentView create(
            String tenantId,
            String workspaceId,
            String appId,
            CreateEnvironmentRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        applicationApplicationService.get(tenantId, workspaceId, appId);
        validate(request);

        EnvironmentEntity entity = new EnvironmentEntity();
        entity.setEnvironmentId(RiskIds.environmentId());
        entity.setTenantId(tenantId);
        entity.setAppId(appId);
        entity.setWorkspaceId(workspaceId);
        entity.setEnvironment(defaultValue(request.environment(), "prod"));
        entity.setDecisionMode(defaultValue(request.decisionMode(), "HYBRID"));
        entity.setFailPolicy(defaultValue(request.failPolicy(), "FAIL_CLOSED"));
        entity.setStaticFailAction(defaultValue(request.staticFailAction(), "REVIEW"));
        entity.setActiveSnapshotVersion(0L);
        entity.setDecisionTimeoutMs(defaultInt(request.decisionTimeoutMs(), 3000));
        entity.setMaxQps(defaultInt(request.maxQps(), 10000));
        entity.setMaxBurst(defaultInt(request.maxBurst(), 20000));
        entity.setQueueTimeoutMs(defaultInt(request.queueTimeoutMs(), 2000));
        entity.setCircuitBreakerWindowSec(defaultInt(request.circuitBreakerWindowSec(), 60));
        entity.setFailureThreshold(defaultInt(request.failureThreshold(), 20));
        entity.setRoutingNamespace(request.routingNamespace());
        entity.setResourceRouteId(request.resourceRouteId());
        entity.setMaintenanceMode(false);
        entity.setStatus("OFFLINE");
        entity.setRowStatus("ACTIVE");
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(entity.getCreatedAt());
        entity.setCreatedBy(operatorId);
        entity.setUpdatedBy(operatorId);
        entity.setRowVersion(1L);
        entity.setRequestId(requestId);
        entity.setTraceId(traceId);
        entity.setSourceRequestId(requestId);

        environmentMapper.insert(entity);
        ManagedDataChannelProvisioner.ProvisionedRoute route =
                managedDataChannelProvisioner.provision(
                        tenantId,
                        workspaceId,
                        appId,
                        entity.getEnvironmentId(),
                        entity.getMaxQps(),
                        operatorId,
                        requestId,
                        traceId);
        entity.setResourceRouteId(route.resourceRouteId());
        entity.setRoutingNamespace(route.routingNamespace());
        return toView(entity);
    }

    @Transactional(readOnly = true)
    public EnvironmentView get(
            String tenantId, String workspaceId, String appId, String environmentId) {
        EnvironmentEntity entity =
                environmentMapper.selectOne(
                        new LambdaQueryWrapper<EnvironmentEntity>()
                                .eq(EnvironmentEntity::getTenantId, tenantId)
                                .eq(EnvironmentEntity::getWorkspaceId, workspaceId)
                                .eq(EnvironmentEntity::getAppId, appId)
                                .eq(EnvironmentEntity::getEnvironmentId, environmentId)
                                .eq(EnvironmentEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (entity == null) {
            throw new IllegalArgumentException(
                    "environment not found in tenant app scope: " + environmentId);
        }
        return toView(entity);
    }

    @Transactional(readOnly = true)
    public List<EnvironmentView> list(String tenantId, String workspaceId, String appId) {
        applicationApplicationService.get(tenantId, workspaceId, appId);
        return environmentMapper
                .selectList(
                        new LambdaQueryWrapper<EnvironmentEntity>()
                                .eq(EnvironmentEntity::getTenantId, tenantId)
                                .eq(EnvironmentEntity::getWorkspaceId, workspaceId)
                                .eq(EnvironmentEntity::getAppId, appId)
                                .eq(EnvironmentEntity::getRowStatus, "ACTIVE")
                                .orderByAsc(EnvironmentEntity::getCreatedAt))
                .stream()
                .map(EnvironmentApplicationService::toView)
                .toList();
    }

    private static void validate(CreateEnvironmentRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("request must not be null");
        }
        require(request.environment(), "environment");
        if (!request.environment().matches("[a-z0-9][a-z0-9_-]{1,31}")) {
            throw new IllegalArgumentException(
                    "environment must contain lowercase letters, digits, '_' or '-'");
        }
        positive(request.decisionTimeoutMs(), "decisionTimeoutMs");
        positive(request.maxQps(), "maxQps");
        positive(request.maxBurst(), "maxBurst");
    }

    private static void require(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }

    private static void positive(Integer value, String field) {
        if (value != null && value <= 0) {
            throw new IllegalArgumentException(field + " must be positive");
        }
    }

    private static int defaultInt(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    private static String defaultValue(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private static EnvironmentView toView(EnvironmentEntity entity) {
        return new EnvironmentView(
                entity.getEnvironmentId(),
                entity.getTenantId(),
                entity.getAppId(),
                entity.getWorkspaceId(),
                entity.getEnvironment(),
                entity.getDecisionMode(),
                entity.getFailPolicy(),
                entity.getStaticFailAction(),
                entity.getDecisionTimeoutMs(),
                entity.getMaxQps(),
                entity.getMaxBurst(),
                entity.getStatus(),
                entity.getRoutingNamespace(),
                entity.getResourceRouteId(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
