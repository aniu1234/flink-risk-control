package com.qinyadan.risk.control.tenant.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import com.qinyadan.risk.control.tenant.api.ApplicationView;
import com.qinyadan.risk.control.tenant.api.EnvironmentView;
import com.qinyadan.risk.control.tenant.api.TenantResourceTreeView;
import com.qinyadan.risk.control.tenant.api.TenantView;
import com.qinyadan.risk.control.tenant.api.WorkspaceView;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TenantResourceTreeApplicationServiceTest {
    @Mock TenantApplicationService tenantApplicationService;
    @Mock WorkspaceApplicationService workspaceApplicationService;
    @Mock ApplicationApplicationService applicationApplicationService;
    @Mock EnvironmentApplicationService environmentApplicationService;
    @InjectMocks TenantResourceTreeApplicationService service;

    @Test
    void buildsTenantScopedResourceTree() {
        LocalDateTime now = LocalDateTime.now();
        TenantView tenant =
                new TenantView(
                        "t1",
                        "tenant",
                        "Tenant",
                        "Tenant",
                        "ENTERPRISE",
                        "BASIC",
                        "SHARED",
                        "ACTIVE",
                        "CN",
                        "Asia/Shanghai",
                        null,
                        null,
                        now,
                        now);
        WorkspaceView workspace =
                new WorkspaceView(
                        "w1", "t1", "default", "Default", null, null, 200, 50, true, false,
                        "ACTIVE", now, now);
        ApplicationView application =
                new ApplicationView(
                        "a1",
                        "t1",
                        "w1",
                        "risk",
                        "Risk",
                        "GENERAL",
                        "Asia/Shanghai",
                        "ACCOUNT",
                        null,
                        false,
                        false,
                        "ACTIVE",
                        now,
                        now);
        EnvironmentView environment =
                new EnvironmentView(
                        "e1",
                        "t1",
                        "a1",
                        "w1",
                        "prod",
                        "HYBRID",
                        "FAIL_CLOSED",
                        "REVIEW",
                        3000,
                        10000,
                        20000,
                        "ONLINE",
                        "risk-prod",
                        "route-1",
                        now,
                        now);
        when(tenantApplicationService.get("t1")).thenReturn(tenant);
        when(workspaceApplicationService.list("t1")).thenReturn(List.of(workspace));
        when(applicationApplicationService.list("t1", "w1")).thenReturn(List.of(application));
        when(environmentApplicationService.list("t1", "w1", "a1")).thenReturn(List.of(environment));

        TenantResourceTreeView result = service.get("t1");

        assertEquals("t1", result.tenant().getTenantId());
        assertEquals("w1", result.workspaces().get(0).workspace().getWorkspaceId());
        assertEquals("a1", result.workspaces().get(0).applications().get(0).application().appId());
        assertEquals(
                "e1",
                result.workspaces()
                        .get(0)
                        .applications()
                        .get(0)
                        .environments()
                        .get(0)
                        .environmentId());
    }
}
