package com.qinyadan.risk.control.identity.api;

import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.qinyadan.risk.control.entitlement.api.QuotaEntitlementController;
import com.qinyadan.risk.control.release.api.ReleaseController;
import com.qinyadan.risk.control.riskops.api.RiskOperationController;
import com.qinyadan.risk.control.strategy.api.StrategyController;
import com.qinyadan.risk.control.tenant.api.ApplicationController;
import com.qinyadan.risk.control.tenant.api.EnvironmentController;
import com.qinyadan.risk.control.tenant.api.ProductionOnboardingController;
import com.qinyadan.risk.control.tenant.api.TenantOnboardingController;
import com.qinyadan.risk.control.tenant.api.TrialOnboardingCompletionController;
import com.qinyadan.risk.control.tenant.api.WorkspaceController;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RequestHeader;

class TrustedActorHeaderContractTest {
    @Test
    void externalControllersDoNotAcceptClientSuppliedOperatorIdentity() {
        for (Class<?> controller :
                new Class<?>[] {
                    TenantMemberController.class,
                    RbacController.class,
                    InvitationController.class,
                    IdentitySessionController.class,
                    WorkspaceController.class,
                    ApplicationController.class,
                    EnvironmentController.class,
                    ProductionOnboardingController.class,
                    TenantOnboardingController.class,
                    TrialOnboardingCompletionController.class,
                    StrategyController.class,
                    ReleaseController.class,
                    RiskOperationController.class,
                    QuotaEntitlementController.class
                }) {
            for (Method method : controller.getDeclaredMethods()) {
                for (var parameter : method.getParameters()) {
                    RequestHeader header = parameter.getAnnotation(RequestHeader.class);
                    if (header != null) {
                        assertNotEquals(
                                "X-Operator-Id",
                                header.value(),
                                controller.getSimpleName() + "#" + method.getName());
                    }
                }
            }
        }
    }
}
