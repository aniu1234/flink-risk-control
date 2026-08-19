package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingCommand;

public record ProductionOnboardingCompensationRequest(
        ProductionOnboardingCommand command,
        String reason
) {
}
