package com.qinyadan.risk.contracts.onboarding;

import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

@ActivityInterface
public interface ProductionOnboardingActivities {
    @ActivityMethod
    ProductionOnboardingActivityResult execute(
            ProductionOnboardingCommand command, String stepCode);

    @ActivityMethod
    void compensate(ProductionOnboardingCommand command, String stepCode, String reason);

    @ActivityMethod
    void fail(ProductionOnboardingCommand command, String reason);
}
