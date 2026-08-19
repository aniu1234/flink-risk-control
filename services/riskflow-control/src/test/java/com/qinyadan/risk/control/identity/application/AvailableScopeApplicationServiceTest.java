package com.qinyadan.risk.control.identity.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.identity.api.AvailableScopesView;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberEntity;
import com.qinyadan.risk.control.identity.infrastructure.TenantMemberMapper;
import com.qinyadan.risk.control.tenant.infrastructure.ApplicationEntity;
import com.qinyadan.risk.control.tenant.infrastructure.ApplicationMapper;
import com.qinyadan.risk.control.tenant.infrastructure.EnvironmentEntity;
import com.qinyadan.risk.control.tenant.infrastructure.EnvironmentMapper;
import com.qinyadan.risk.control.tenant.infrastructure.TenantEntity;
import com.qinyadan.risk.control.tenant.infrastructure.TenantMapper;
import com.qinyadan.risk.control.tenant.infrastructure.WorkspaceEntity;
import com.qinyadan.risk.control.tenant.infrastructure.WorkspaceMapper;
import com.qinyadan.risk.platform.context.TenantContext;
import java.util.List;
import org.junit.jupiter.api.Test;

class AvailableScopeApplicationServiceTest {
    private final TenantMemberMapper memberMapper = mock(TenantMemberMapper.class);
    private final TenantMapper tenantMapper = mock(TenantMapper.class);
    private final WorkspaceMapper workspaceMapper = mock(WorkspaceMapper.class);
    private final ApplicationMapper applicationMapper = mock(ApplicationMapper.class);
    private final EnvironmentMapper environmentMapper = mock(EnvironmentMapper.class);
    private final AvailableScopeApplicationService service =
            new AvailableScopeApplicationService(
                    memberMapper,
                    tenantMapper,
                    workspaceMapper,
                    applicationMapper,
                    environmentMapper);

    @Test
    @SuppressWarnings("unchecked")
    void returnsOnlyWorkspaceCoveredByActiveMembership() {
        when(memberMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(member()));
        when(tenantMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(tenant()));
        when(workspaceMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(workspace("workspace-1"), workspace("workspace-leaked")));
        when(applicationMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(application()));
        when(environmentMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(environment()));

        AvailableScopesView result =
                service.list(
                        TenantContext.fromTrustedClaims(
                                "tenant-1", "workspace-1", "app-1", "environment-1", "user-1"));

        assertEquals("user-1", result.userId());
        assertEquals(1, result.tenants().size());
        assertEquals(1, result.tenants().get(0).workspaces().size());
        assertEquals("workspace-1", result.tenants().get(0).workspaces().get(0).workspaceId());
        assertTrue(
                result.tenants()
                        .get(0)
                        .workspaces()
                        .get(0)
                        .applications()
                        .get(0)
                        .environments()
                        .get(0)
                        .current());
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

    private static TenantEntity tenant() {
        TenantEntity value = new TenantEntity();
        value.setTenantId("tenant-1");
        value.setTenantCode("tenant");
        value.setTenantName("Tenant");
        value.setStatus("ACTIVE");
        value.setRowStatus("ACTIVE");
        return value;
    }

    private static WorkspaceEntity workspace(String id) {
        WorkspaceEntity value = new WorkspaceEntity();
        value.setWorkspaceId(id);
        value.setTenantId("tenant-1");
        value.setWorkspaceCode(id);
        value.setWorkspaceName(id);
        value.setStatus("ACTIVE");
        value.setRowStatus("ACTIVE");
        return value;
    }

    private static ApplicationEntity application() {
        ApplicationEntity value = new ApplicationEntity();
        value.setAppId("app-1");
        value.setTenantId("tenant-1");
        value.setWorkspaceId("workspace-1");
        value.setAppCode("app");
        value.setAppName("App");
        value.setStatus("ONLINE");
        value.setRowStatus("ACTIVE");
        return value;
    }

    private static EnvironmentEntity environment() {
        EnvironmentEntity value = new EnvironmentEntity();
        value.setEnvironmentId("environment-1");
        value.setTenantId("tenant-1");
        value.setWorkspaceId("workspace-1");
        value.setAppId("app-1");
        value.setEnvironment("PROD");
        value.setStatus("ONLINE");
        value.setRowStatus("ACTIVE");
        return value;
    }
}
