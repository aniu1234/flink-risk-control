package com.qinyadan.risk.control.identity.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberMapper;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberRoleEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberRoleMapper;
import com.qinyadan.risk.control.identity.infrastructure.TenantPermissionEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantPermissionMapper;
import com.qinyadan.risk.control.identity.infrastructure.TenantRoleEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantRoleMapper;
import com.qinyadan.risk.control.identity.infrastructure.TenantRolePermissionEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantRolePermissionMapper;
import com.qinyadan.risk.platform.context.TenantContext;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class PermissionAuthorizer {
    private final TenantMemberMapper memberMapper;
    private final TenantMemberRoleMapper memberRoleMapper;
    private final TenantRoleMapper roleMapper;
    private final TenantRolePermissionMapper rolePermissionMapper;
    private final TenantPermissionMapper permissionMapper;

    public PermissionAuthorizer(TenantMemberMapper memberMapper,
                                TenantMemberRoleMapper memberRoleMapper,
                                TenantRoleMapper roleMapper,
                                TenantRolePermissionMapper rolePermissionMapper,
                                TenantPermissionMapper permissionMapper) {
        this.memberMapper = memberMapper;
        this.memberRoleMapper = memberRoleMapper;
        this.roleMapper = roleMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.permissionMapper = permissionMapper;
    }

    public boolean isAllowed(TenantContext context, String permissionCode) {
        TenantMemberEntity member = memberMapper.selectOne(new LambdaQueryWrapper<TenantMemberEntity>()
                .eq(TenantMemberEntity::getTenantId, context.getTenantId())
                .eq(TenantMemberEntity::getUserId, context.getSubjectId())
                .eq(TenantMemberEntity::getStatus, "ACTIVE")
                .eq(TenantMemberEntity::getRowStatus, "ACTIVE")
                .last("LIMIT 1"));
        if (member == null) return false;

        LocalDateTime now = LocalDateTime.now();
        List<TenantMemberRoleEntity> bindings = memberRoleMapper.selectList(new LambdaQueryWrapper<TenantMemberRoleEntity>()
                .eq(TenantMemberRoleEntity::getTenantId, context.getTenantId())
                .eq(TenantMemberRoleEntity::getMemberId, member.getMemberId())
                .eq(TenantMemberRoleEntity::getStatus, "ACTIVE")
                .eq(TenantMemberRoleEntity::getRowStatus, "ACTIVE")
                .and(w -> w.isNull(TenantMemberRoleEntity::getEffectiveFrom)
                        .or().le(TenantMemberRoleEntity::getEffectiveFrom, now))
                .and(w -> w.isNull(TenantMemberRoleEntity::getEffectiveTo)
                        .or().gt(TenantMemberRoleEntity::getEffectiveTo, now))
                .and(w -> w.isNull(TenantMemberRoleEntity::getExpiresAt)
                        .or().gt(TenantMemberRoleEntity::getExpiresAt, now)));

        boolean allowed = false;
        for (TenantMemberRoleEntity binding : bindings) {
            if (!matchesScope(binding, context)) continue;
            TenantRoleEntity role = roleMapper.selectOne(new LambdaQueryWrapper<TenantRoleEntity>()
                    .eq(TenantRoleEntity::getTenantId, context.getTenantId())
                    .eq(TenantRoleEntity::getRoleId, binding.getRoleId())
                    .eq(TenantRoleEntity::getStatus, "ACTIVE")
                    .eq(TenantRoleEntity::getRowStatus, "ACTIVE")
                    .last("LIMIT 1"));
            if (role == null) continue;

            List<TenantRolePermissionEntity> relations = rolePermissionMapper.selectList(
                    new LambdaQueryWrapper<TenantRolePermissionEntity>()
                            .eq(TenantRolePermissionEntity::getTenantId, context.getTenantId())
                            .eq(TenantRolePermissionEntity::getRoleId, role.getRoleId())
                            .eq(TenantRolePermissionEntity::getRowStatus, "ACTIVE"));
            for (TenantRolePermissionEntity relation : relations) {
                TenantPermissionEntity permission = permissionMapper.selectOne(
                        new LambdaQueryWrapper<TenantPermissionEntity>()
                                .eq(TenantPermissionEntity::getTenantId, context.getTenantId())
                                .eq(TenantPermissionEntity::getPermissionId, relation.getPermissionId())
                                .eq(TenantPermissionEntity::getPermissionCode, permissionCode)
                                .eq(TenantPermissionEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
                if (permission == null || !matchesScope(binding, context)) continue;
                if ("DENY".equals(permission.getEffect())) return false;
                allowed = true;
            }
        }
        return allowed;
    }

    private static boolean matchesScope(TenantMemberRoleEntity binding, TenantContext context) {
        return (binding.getWorkspaceId() == null || Objects.equals(binding.getWorkspaceId(), context.getWorkspaceId()))
                && (binding.getAppId() == null || Objects.equals(binding.getAppId(), context.getAppId()))
                && (binding.getEnvironmentId() == null || Objects.equals(binding.getEnvironmentId(), context.getEnvironment()));
    }
}
