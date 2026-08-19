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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PermissionAuthorizer {
    private final TenantMemberMapper memberMapper;
    private final TenantMemberRoleMapper memberRoleMapper;
    private final TenantRoleMapper roleMapper;
    private final TenantRolePermissionMapper rolePermissionMapper;
    private final TenantPermissionMapper permissionMapper;

    @Transactional(readOnly = true)
    public boolean isAllowed(TenantContext context, String permissionCode) {
        return resolve(context).isAllowed(permissionCode);
    }

    @Transactional(readOnly = true)
    public EffectivePermissions resolve(TenantContext context) {
        LocalDateTime now = LocalDateTime.now();
        TenantMemberEntity member =
                memberMapper.selectOne(
                        new LambdaQueryWrapper<TenantMemberEntity>()
                                .eq(TenantMemberEntity::getTenantId, context.getTenantId())
                                .eq(TenantMemberEntity::getUserId, context.getSubjectId())
                                .eq(TenantMemberEntity::getStatus, "ACTIVE")
                                .eq(TenantMemberEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (member == null
                || member.getExpiredAt() != null && !member.getExpiredAt().isAfter(now)) {
            return EffectivePermissions.empty();
        }

        List<TenantMemberRoleEntity> bindings =
                memberRoleMapper
                        .selectList(
                                new LambdaQueryWrapper<TenantMemberRoleEntity>()
                                        .eq(
                                                TenantMemberRoleEntity::getTenantId,
                                                context.getTenantId())
                                        .eq(
                                                TenantMemberRoleEntity::getMemberId,
                                                member.getMemberId())
                                        .eq(TenantMemberRoleEntity::getStatus, "ACTIVE")
                                        .eq(TenantMemberRoleEntity::getRowStatus, "ACTIVE"))
                        .stream()
                        .filter(binding -> isActive(binding, now) && matchesScope(binding, context))
                        .toList();
        if (bindings.isEmpty()) return EffectivePermissions.empty();

        Set<String> roleIds =
                bindings.stream()
                        .map(TenantMemberRoleEntity::getRoleId)
                        .collect(Collectors.toSet());
        Map<String, TenantRoleEntity> roles =
                roleMapper
                        .selectList(
                                new LambdaQueryWrapper<TenantRoleEntity>()
                                        .eq(TenantRoleEntity::getTenantId, context.getTenantId())
                                        .in(TenantRoleEntity::getRoleId, roleIds)
                                        .eq(TenantRoleEntity::getStatus, "ACTIVE")
                                        .eq(TenantRoleEntity::getRowStatus, "ACTIVE"))
                        .stream()
                        .filter(role -> isActive(role, now))
                        .collect(
                                Collectors.toMap(
                                        TenantRoleEntity::getRoleId,
                                        Function.identity(),
                                        (left, right) -> left));
        if (roles.isEmpty()) return EffectivePermissions.empty();

        List<TenantRolePermissionEntity> relations =
                rolePermissionMapper
                        .selectList(
                                new LambdaQueryWrapper<TenantRolePermissionEntity>()
                                        .eq(
                                                TenantRolePermissionEntity::getTenantId,
                                                context.getTenantId())
                                        .in(TenantRolePermissionEntity::getRoleId, roles.keySet())
                                        .eq(TenantRolePermissionEntity::getRowStatus, "ACTIVE"))
                        .stream()
                        .filter(relation -> roles.containsKey(relation.getRoleId()))
                        .filter(
                                relation ->
                                        relation.getExpiredAt() == null
                                                || relation.getExpiredAt().isAfter(now))
                        .toList();
        if (relations.isEmpty()) return EffectivePermissions.empty();

        Set<String> permissionIds =
                relations.stream()
                        .map(TenantRolePermissionEntity::getPermissionId)
                        .collect(Collectors.toSet());
        Map<String, TenantPermissionEntity> permissions =
                permissionMapper
                        .selectList(
                                new LambdaQueryWrapper<TenantPermissionEntity>()
                                        .eq(
                                                TenantPermissionEntity::getTenantId,
                                                context.getTenantId())
                                        .in(TenantPermissionEntity::getPermissionId, permissionIds)
                                        .eq(TenantPermissionEntity::getRowStatus, "ACTIVE"))
                        .stream()
                        .filter(
                                permission ->
                                        context.getTenantId().equals(permission.getTenantId()))
                        .collect(
                                Collectors.toMap(
                                        TenantPermissionEntity::getPermissionId,
                                        Function.identity(),
                                        (left, right) -> left));

        Set<String> allowed = new TreeSet<>();
        Set<String> denied = new TreeSet<>();
        for (TenantRolePermissionEntity relation : relations) {
            TenantPermissionEntity permission = permissions.get(relation.getPermissionId());
            if (permission == null || permission.getPermissionCode() == null) continue;
            if ("DENY".equals(permission.getEffect())) {
                denied.add(permission.getPermissionCode());
            } else if ("ALLOW".equals(permission.getEffect())) {
                allowed.add(permission.getPermissionCode());
            }
        }
        allowed.removeAll(denied);
        return new EffectivePermissions(allowed, denied);
    }

    private static boolean isActive(TenantMemberRoleEntity binding, LocalDateTime now) {
        return (binding.getEffectiveFrom() == null || !binding.getEffectiveFrom().isAfter(now))
                && (binding.getEffectiveTo() == null || binding.getEffectiveTo().isAfter(now))
                && (binding.getExpiresAt() == null || binding.getExpiresAt().isAfter(now));
    }

    private static boolean isActive(TenantRoleEntity role, LocalDateTime now) {
        return (role.getEffectiveFrom() == null || !role.getEffectiveFrom().isAfter(now))
                && (role.getEffectiveTo() == null || role.getEffectiveTo().isAfter(now));
    }

    private static boolean matchesScope(TenantMemberRoleEntity binding, TenantContext context) {
        return (binding.getWorkspaceId() == null
                        || Objects.equals(binding.getWorkspaceId(), context.getWorkspaceId()))
                && (binding.getAppId() == null
                        || Objects.equals(binding.getAppId(), context.getAppId()))
                && (binding.getEnvironmentId() == null
                        || Objects.equals(binding.getEnvironmentId(), context.getEnvironment()));
    }

    public record EffectivePermissions(Set<String> allowed, Set<String> denied) {
        public EffectivePermissions {
            allowed = Set.copyOf(allowed);
            denied = Set.copyOf(denied);
        }

        public boolean isAllowed(String permissionCode) {
            return permissionCode != null
                    && allowed.contains(permissionCode)
                    && !denied.contains(permissionCode);
        }

        public static EffectivePermissions empty() {
            return new EffectivePermissions(Set.of(), Set.of());
        }
    }
}
