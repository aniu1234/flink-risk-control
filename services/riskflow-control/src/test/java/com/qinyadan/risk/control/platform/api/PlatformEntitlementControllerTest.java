package com.qinyadan.risk.control.platform.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.qinyadan.risk.control.entitlement.application.QuotaEntitlementApplicationService;
import com.qinyadan.risk.platform.context.PlatformContext;
import com.qinyadan.risk.platform.context.PlatformContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class PlatformEntitlementControllerTest {
    private final QuotaEntitlementApplicationService service =
            mock(QuotaEntitlementApplicationService.class);
    private final PlatformEntitlementController controller =
            new PlatformEntitlementController(service);

    @AfterEach
    void clearContext() {
        PlatformContextHolder.clear();
    }

    @Test
    void derivesPlanAuditActorFromPlatformContext() {
        PlatformContextHolder.set(PlatformContext.fromTrustedClaims("platform-user-1"));

        controller.createPlanVersion(null);

        verify(service).createPlanVersion(null, "platform-user-1");
    }

    @Test
    void declaresSeparateReadAndWritePermissions() throws Exception {
        assertEquals(
                "platform.entitlement.read",
                PlatformEntitlementController.class
                        .getMethod("listPlans")
                        .getAnnotation(RequirePlatformPermission.class)
                        .value());
        assertEquals(
                "platform.entitlement.write",
                PlatformEntitlementController.class
                        .getMethod(
                                "createPlanVersion",
                                com.qinyadan.risk.control.entitlement.api.QuotaRequests
                                        .CreatePlanVersion.class)
                        .getAnnotation(RequirePlatformPermission.class)
                        .value());
    }
}
