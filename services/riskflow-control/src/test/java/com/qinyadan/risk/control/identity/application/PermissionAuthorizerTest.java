package com.qinyadan.risk.control.identity.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.identity.api.CurrentAccessView;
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
import java.util.List;
import org.junit.jupiter.api.Test;

class PermissionAuthorizerTest {
    private final TenantMemberMapper memberMapper = mock(TenantMemberMapper.class);
    private final TenantMemberRoleMapper memberRoleMapper = mock(TenantMemberRoleMapper.class);
    private final TenantRoleMapper roleMapper = mock(TenantRoleMapper.class);
    private final TenantRolePermissionMapper rolePermissionMapper =
            mock(TenantRolePermissionMapper.class);
    private final TenantPermissionMapper permissionMapper = mock(TenantPermissionMapper.class);
    private final PermissionAuthorizer authorizer =
            new PermissionAuthorizer(
                    memberMapper,
                    memberRoleMapper,
                    roleMapper,
                    rolePermissionMapper,
                    permissionMapper);
    private final CurrentAccessApplicationService service =
            new CurrentAccessApplicationService(authorizer, new ServerMenuCatalog());

    @Test
    @SuppressWarnings("unchecked")
    void denyOverridesAllowAndRemovesProtectedMenu() {
        when(memberMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(member());
        when(memberRoleMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(
                        List.of(
                                binding("binding-allow", "role-allow"),
                                binding("binding-deny", "role-deny")));
        when(roleMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(role("role-allow"), role("role-deny")));
        when(rolePermissionMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(
                        List.of(
                                relation("relation-strategy", "role-allow", "permission-strategy"),
                                relation(
                                        "relation-release-allow",
                                        "role-allow",
                                        "permission-release-allow"),
                                relation(
                                        "relation-release-deny",
                                        "role-deny",
                                        "permission-release-deny")));
        when(permissionMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(
                        List.of(
                                permission(
                                        "permission-strategy", "strategy.rule_set.read", "ALLOW"),
                                permission("permission-release-allow", "release.read", "ALLOW"),
                                permission("permission-release-deny", "release.read", "DENY")));

        CurrentAccessView result =
                service.get(
                        TenantContext.fromTrustedClaims(
                                "tenant-1", "workspace-1", "app-1", "environment-1", "user-1"));

        assertEquals(List.of("strategy.rule_set.read"), result.allowedPermissions());
        assertEquals(List.of("release.read"), result.deniedPermissions());
        assertTrue(result.allowedPermissions().contains("strategy.rule_set.read"));
        assertFalse(result.allowedPermissions().contains("release.read"));
        assertTrue(result.menus().stream().anyMatch(menu -> menu.key().equals("strategy")));
        assertTrue(result.menus().stream().noneMatch(menu -> menu.key().equals("release")));
    }

    private static TenantMemberEntity member() {
        TenantMemberEntity value = new TenantMemberEntity();
        value.setMemberId("member-1");
        value.setTenantId("tenant-1");
        value.setUserId("user-1");
        value.setWorkspaceId("workspace-1");
        value.setStatus("ACTIVE");
        value.setRowStatus("ACTIVE");
        return value;
    }

    private static TenantMemberRoleEntity binding(String id, String roleId) {
        TenantMemberRoleEntity value = new TenantMemberRoleEntity();
        value.setMemberRoleId(id);
        value.setTenantId("tenant-1");
        value.setMemberId("member-1");
        value.setRoleId(roleId);
        value.setWorkspaceId("workspace-1");
        value.setAppId("app-1");
        value.setRowStatus("ACTIVE");
        return value;
    }

    private static TenantRoleEntity role(String id) {
        TenantRoleEntity value = new TenantRoleEntity();
        value.setRoleId(id);
        value.setTenantId("tenant-1");
        value.setRoleCode(id);
        value.setStatus("ACTIVE");
        value.setRowStatus("ACTIVE");
        return value;
    }

    private static TenantRolePermissionEntity relation(
            String id, String roleId, String permissionId) {
        TenantRolePermissionEntity value = new TenantRolePermissionEntity();
        value.setTenantId("tenant-1");
        value.setRoleId(roleId);
        value.setPermissionId(permissionId);
        value.setRowStatus("ACTIVE");
        return value;
    }

    private static TenantPermissionEntity permission(String id, String code, String effect) {
        TenantPermissionEntity value = new TenantPermissionEntity();
        value.setPermissionId(id);
        value.setTenantId("tenant-1");
        value.setPermissionCode(code);
        value.setEffect(effect);
        value.setRowStatus("ACTIVE");
        return value;
    }
}
