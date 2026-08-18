package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.control.credential.api.CredentialSecretView;
import com.qinyadan.risk.control.entitlement.api.TrialEntitlementView;
import com.qinyadan.risk.control.identity.api.MemberView;
import com.qinyadan.risk.control.identity.api.RoleView;

public record CompleteTrialOnboardingView(
        String onboardingTaskId,
        String status,
        String tenantId,
        String tenantStatus,
        MemberView administrator,
        RoleView ownerRole,
        TrialEntitlementView entitlement,
        CredentialSecretView credential
) {
}
