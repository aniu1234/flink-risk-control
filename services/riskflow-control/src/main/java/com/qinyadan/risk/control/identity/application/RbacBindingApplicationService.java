package com.qinyadan.risk.control.identity.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.identity.api.BindMemberRoleRequest;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberRoleEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberRoleMapper;
import com.qinyadan.risk.control.identity.infrastructure.TenantPermissionEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantPermissionMapper;
import com.qinyadan.risk.control.identity.infrastructure.TenantRoleEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantRoleMapper;
import com.qinyadan.risk.control.identity.infrastructure.TenantRolePermissionEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantRolePermissionMapper;
import com.qinyadan.risk.control.tenant.application.ApplicationApplicationService;
import com.qinyadan.risk.control.tenant.application.EnvironmentApplicationService;
import com.qinyadan.risk.control.tenant.application.TenantApplicationService;
import com.qinyadan.risk.control.tenant.application.WorkspaceApplicationService;
import com.qinyadan.risk.platform.id.RiskIds;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RbacBindingApplicationService {
    private final TenantApplicationService tenantApplicationService;
    private final TenantMemberApplicationService memberApplicationService;
    private final WorkspaceApplicationService workspaceApplicationService;
    private final ApplicationApplicationService applicationApplicationService;
    private final EnvironmentApplicationService environmentApplicationService;
    private final TenantRoleMapper roleMapper;
    private final TenantPermissionMapper permissionMapper;
    private final TenantRolePermissionMapper rolePermissionMapper;
    private final TenantMemberRoleMapper memberRoleMapper;

    public RbacBindingApplicationService(
            TenantApplicationService tenantApplicationService,
            TenantMemberApplicationService memberApplicationService,
            WorkspaceApplicationService workspaceApplicationService,
            ApplicationApplicationService applicationApplicationService,
            EnvironmentApplicationService environmentApplicationService,
            TenantRoleMapper roleMapper,
            TenantPermissionMapper permissionMapper,
            TenantRolePermissionMapper rolePermissionMapper,
            TenantMemberRoleMapper memberRoleMapper) {
        this.tenantApplicationService = tenantApplicationService;
        this.memberApplicationService = memberApplicationService;
        this.workspaceApplicationService = workspaceApplicationService;
        this.applicationApplicationService = applicationApplicationService;
        this.environmentApplicationService = environmentApplicationService;
        this.roleMapper = roleMapper;
        this.permissionMapper = permissionMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.memberRoleMapper = memberRoleMapper;
    }

    @Transactional
    public void bindPermission(
            String tenantId,
            String roleId,
            String permissionId,
            String operatorId,
            String requestId,
            String traceId) {
        tenantApplicationService.get(tenantId);
        role(tenantId, roleId);
        permission(tenantId, permissionId);
        TenantRolePermissionEntity existing =
                rolePermissionMapper.selectOne(
                        new LambdaQueryWrapper<TenantRolePermissionEntity>()
                                .eq(TenantRolePermissionEntity::getTenantId, tenantId)
                                .eq(TenantRolePermissionEntity::getRoleId, roleId)
                                .eq(TenantRolePermissionEntity::getPermissionId, permissionId)
                                .eq(TenantRolePermissionEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (existing != null)
            throw new IllegalArgumentException("permission is already bound to role");

        TenantRolePermissionEntity relation = new TenantRolePermissionEntity();
        relation.setRelationId(RiskIds.relationId());
        relation.setTenantId(tenantId);
        relation.setRoleId(roleId);
        relation.setPermissionId(permissionId);
        relation.setGrantedBy(operatorId);
        relation.setGrantedAt(LocalDateTime.now());
        relation.setRowStatus("ACTIVE");
        relation.setCreatedAt(LocalDateTime.now());
        relation.setUpdatedAt(relation.getCreatedAt());
        relation.setCreatedBy(operatorId);
        relation.setUpdatedBy(operatorId);
        relation.setRowVersion(1L);
        relation.setRequestId(requestId);
        relation.setTraceId(traceId);
        rolePermissionMapper.insert(relation);
    }

    @Transactional
    public void bindMemberRole(
            String tenantId,
            String memberId,
            String roleId,
            BindMemberRoleRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        tenantApplicationService.get(tenantId);
        memberApplicationService.get(tenantId, memberId);
        role(tenantId, roleId);
        if (request != null && request.workspaceId() != null) {
            workspaceApplicationService.get(tenantId, request.workspaceId());
        }
        if (request != null && request.appId() != null && request.workspaceId() != null) {
            applicationApplicationService.get(tenantId, request.workspaceId(), request.appId());
        }
        if (request != null
                && request.environmentId() != null
                && request.workspaceId() != null
                && request.appId() != null) {
            environmentApplicationService.get(
                    tenantId, request.workspaceId(), request.appId(), request.environmentId());
        }

        TenantMemberRoleEntity relation = new TenantMemberRoleEntity();
        relation.setMemberRoleId(RiskIds.memberRoleId());
        relation.setTenantId(tenantId);
        relation.setMemberId(memberId);
        relation.setRoleId(roleId);
        relation.setWorkspaceId(request == null ? null : request.workspaceId());
        relation.setAppId(request == null ? null : request.appId());
        relation.setEnvironmentId(request == null ? null : request.environmentId());
        relation.setStatus("ACTIVE");
        relation.setEffectiveFrom(LocalDateTime.now());
        relation.setDefaultRole(request != null && Boolean.TRUE.equals(request.defaultRole()));
        relation.setRowStatus("ACTIVE");
        relation.setCreatedAt(LocalDateTime.now());
        relation.setUpdatedAt(relation.getCreatedAt());
        relation.setCreatedBy(operatorId);
        relation.setUpdatedBy(operatorId);
        relation.setRowVersion(1L);
        relation.setRequestId(requestId);
        relation.setTraceId(traceId);
        relation.setSourceRequestId(requestId);
        memberRoleMapper.insert(relation);
    }

    private TenantRoleEntity role(String tenantId, String roleId) {
        TenantRoleEntity role =
                roleMapper.selectOne(
                        new LambdaQueryWrapper<TenantRoleEntity>()
                                .eq(TenantRoleEntity::getTenantId, tenantId)
                                .eq(TenantRoleEntity::getRoleId, roleId)
                                .eq(TenantRoleEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (role == null)
            throw new IllegalArgumentException("role not found in tenant scope: " + roleId);
        return role;
    }

    private TenantPermissionEntity permission(String tenantId, String permissionId) {
        TenantPermissionEntity permission =
                permissionMapper.selectOne(
                        new LambdaQueryWrapper<TenantPermissionEntity>()
                                .eq(TenantPermissionEntity::getTenantId, tenantId)
                                .eq(TenantPermissionEntity::getPermissionId, permissionId)
                                .eq(TenantPermissionEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (permission == null)
            throw new IllegalArgumentException(
                    "permission not found in tenant scope: " + permissionId);
        return permission;
    }
}
