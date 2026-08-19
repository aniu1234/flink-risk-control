package com.qinyadan.risk.control.tenant.domain;

import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingCommand;

public interface ProductionOnboardingWorkflowGateway {
    boolean enabled();

    String start(ProductionOnboardingCommand command);
}
