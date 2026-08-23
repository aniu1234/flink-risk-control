package com.qinyadan.risk.control.tenant.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.qinyadan.risk.control.tenant.application.TenantOnboardingApplicationService;
import com.qinyadan.risk.platform.context.PlatformContext;
import com.qinyadan.risk.platform.context.PlatformContextHolder;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class TenantOnboardingControllerTest {
    private final TenantOnboardingApplicationService service =
            mock(TenantOnboardingApplicationService.class);
    private final MockMvc mockMvc =
            MockMvcBuilders.standaloneSetup(new TenantOnboardingController(service)).build();

    @AfterEach
    void clearContext() {
        PlatformContextHolder.clear();
    }

    @Test
    void postContractReturnsCreatedBaseScope() throws Exception {
        PlatformContextHolder.set(PlatformContext.fromTrustedClaims("platform-user-1"));
        when(service.onboard(
                        any(TenantOnboardingRequest.class),
                        eq("platform-user-1"),
                        eq("request-1"),
                        eq("trace-1")))
                .thenReturn(view());

        mockMvc.perform(
                        post("/api/v1/platform/tenant-onboardings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .header("X-Request-Id", "request-1")
                                .header("X-Operator-Id", "spoofed-operator")
                                .header("X-Trace-Id", "trace-1")
                                .content(
                                        """
                                {
                                  "tenant": {
                                    "tenantCode": "acme_demo",
                                    "tenantName": "Acme Demo"
                                  },
                                  "application": {
                                    "appCode": "checkout",
                                    "appName": "Checkout Risk"
                                  }
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.onboardingTaskId").value("onboarding-1"))
                .andExpect(jsonPath("$.status").value("BASE_SCOPE_READY"))
                .andExpect(jsonPath("$.tenant.status").value("PENDING"))
                .andExpect(jsonPath("$.workspace.workspaceId").value("workspace-1"))
                .andExpect(jsonPath("$.application.appId").value("app-1"))
                .andExpect(jsonPath("$.environments[0].environment").value("sandbox"));

        ArgumentCaptor<TenantOnboardingRequest> request =
                ArgumentCaptor.forClass(TenantOnboardingRequest.class);
        verify(service)
                .onboard(request.capture(), eq("platform-user-1"), eq("request-1"), eq("trace-1"));
        assertEquals("acme_demo", request.getValue().tenant().getTenantCode());
        assertEquals("checkout", request.getValue().application().appCode());
    }

    private static TenantOnboardingView view() {
        LocalDateTime now = LocalDateTime.now();
        TenantView tenant =
                new TenantView(
                        "tenant-1",
                        "acme_demo",
                        "Acme Demo",
                        "Acme Demo",
                        "TRIAL",
                        "BASIC",
                        "SHARED",
                        "PENDING",
                        "CN",
                        "Asia/Shanghai",
                        null,
                        null,
                        now,
                        now);
        WorkspaceView workspace =
                new WorkspaceView(
                        "workspace-1",
                        "tenant-1",
                        "default",
                        "Default Workspace",
                        null,
                        null,
                        200,
                        50,
                        true,
                        false,
                        "ACTIVE",
                        now,
                        now);
        ApplicationView application =
                new ApplicationView(
                        "app-1",
                        "tenant-1",
                        "workspace-1",
                        "checkout",
                        "Checkout Risk",
                        "GENERAL",
                        "Asia/Shanghai",
                        null,
                        null,
                        true,
                        true,
                        "DRAFT",
                        now,
                        now);
        EnvironmentView environment =
                new EnvironmentView(
                        "environment-1",
                        "tenant-1",
                        "app-1",
                        "workspace-1",
                        "sandbox",
                        "SYNC",
                        "FAIL_CLOSED",
                        "REVIEW",
                        3000,
                        1000,
                        2000,
                        "OFFLINE",
                        null,
                        null,
                        now,
                        now);
        return new TenantOnboardingView(
                "onboarding-1",
                "BASE_SCOPE_READY",
                tenant,
                workspace,
                application,
                List.of(environment));
    }
}
