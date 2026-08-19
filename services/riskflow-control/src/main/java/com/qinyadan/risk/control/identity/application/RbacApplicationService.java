package com.qinyadan.risk.control.identity.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.identity.api.CreatePermissionRequest;
import com.qinyadan.risk.control.identity.api.CreateRoleRequest;
import com.qinyadan.risk.control.identity.api.PermissionView;
import com.qinyadan.risk.control.identity.api.RoleView;
import com.qinyadan.risk.control.identity.infrastructure.TenantPermissionEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantPermissionMapper;
import com.qinyadan.risk.control.identity.infrastructure.TenantRoleEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantRoleMapper;
import com.qinyadan.risk.control.tenant.application.TenantApplicationService;
import com.qinyadan.risk.platform.id.RiskIds;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RbacApplicationService {
    private final TenantApplicationService tenantApplicationService;
    private final TenantRoleMapper tenantRoleMapper;
    private final TenantPermissionMapper tenantPermissionMapper;

    public RbacApplicationService(
            TenantApplicationService tenantApplicationService,
            TenantRoleMapper tenantRoleMapper,
            TenantPermissionMapper tenantPermissionMapper) {
        this.tenantApplicationService = tenantApplicationService;
        this.tenantRoleMapper = tenantRoleMapper;
        this.tenantPermissionMapper = tenantPermissionMapper;
    }

    @Transactional
    public RoleView createRole(
            String tenantId,
            CreateRoleRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        tenantApplicationService.get(tenantId);
        require(request == null ? null : request.roleCode(), "roleCode");
        require(request == null ? null : request.name(), "name");
        String scopeType = defaultValue(request.scopeType(), "TENANT");
        if (!scopeType.equals("TENANT")
                && !scopeType.equals("WORKSPACE")
                && !scopeType.equals("APP")) {
            throw new IllegalArgumentException("scopeType must be TENANT, WORKSPACE or APP");
        }

        TenantRoleEntity role = new TenantRoleEntity();
        role.setRoleId(RiskIds.roleId());
        role.setTenantId(tenantId);
        role.setRoleCode(request.roleCode().trim());
        role.setName(request.name().trim());
        role.setDescription(request.description());
        role.setScopeType(scopeType);
        role.setSystemRole(false);
        role.setEditable(true);
        role.setStatus("ACTIVE");
        role.setRowStatus("ACTIVE");
        role.setCreatedAt(LocalDateTime.now());
        role.setUpdatedAt(role.getCreatedAt());
        role.setCreatedBy(operatorId);
        role.setUpdatedBy(operatorId);
        role.setRowVersion(1L);
        role.setRequestId(requestId);
        role.setTraceId(traceId);
        role.setSourceRequestId(requestId);
        tenantRoleMapper.insert(role);
        return toView(role);
    }

    @Transactional
    public PermissionView createPermission(
            String tenantId,
            CreatePermissionRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        tenantApplicationService.get(tenantId);
        require(request == null ? null : request.permissionCode(), "permissionCode");
        require(request == null ? null : request.resourceDomain(), "resourceDomain");
        require(request == null ? null : request.action(), "action");
        String effect = defaultValue(request.effect(), "ALLOW");
        if (!effect.equals("ALLOW") && !effect.equals("DENY")) {
            throw new IllegalArgumentException("effect must be ALLOW or DENY");
        }

        TenantPermissionEntity permission = new TenantPermissionEntity();
        permission.setPermissionId(RiskIds.permissionId());
        permission.setTenantId(tenantId);
        permission.setPermissionCode(request.permissionCode().trim());
        permission.setResourceDomain(request.resourceDomain().trim());
        permission.setAction(request.action().trim());
        permission.setEffect(effect);
        permission.setDescription(request.description());
        permission.setRowStatus("ACTIVE");
        permission.setCreatedAt(LocalDateTime.now());
        permission.setUpdatedAt(permission.getCreatedAt());
        permission.setCreatedBy(operatorId);
        permission.setUpdatedBy(operatorId);
        permission.setRowVersion(1L);
        permission.setRequestId(requestId);
        permission.setTraceId(traceId);
        permission.setSourceRequestId(requestId);
        tenantPermissionMapper.insert(permission);
        return toView(permission);
    }

    @Transactional(readOnly = true)
    public RoleView getRole(String tenantId, String roleId) {
        TenantRoleEntity role =
                tenantRoleMapper.selectOne(
                        new LambdaQueryWrapper<TenantRoleEntity>()
                                .eq(TenantRoleEntity::getTenantId, tenantId)
                                .eq(TenantRoleEntity::getRoleId, roleId)
                                .eq(TenantRoleEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (role == null)
            throw new IllegalArgumentException("role not found in tenant scope: " + roleId);
        return toView(role);
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " must not be blank");
    }

    private static String defaultValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static RoleView toView(TenantRoleEntity role) {
        return new RoleView(
                role.getRoleId(),
                role.getTenantId(),
                role.getRoleCode(),
                role.getName(),
                role.getDescription(),
                role.getScopeType(),
                role.getStatus(),
                role.getCreatedAt());
    }

    private static PermissionView toView(TenantPermissionEntity permission) {
        return new PermissionView(
                permission.getPermissionId(),
                permission.getTenantId(),
                permission.getPermissionCode(),
                permission.getResourceDomain(),
                permission.getAction(),
                permission.getEffect(),
                permission.getDescription(),
                permission.getCreatedAt());
    }
}
