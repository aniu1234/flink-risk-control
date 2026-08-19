package com.qinyadan.risk.contracts.lifecycle;

import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

@ActivityInterface
public interface TenantLifecycleActivities {
    @ActivityMethod
    TenantLifecycleActivityResult execute(TenantLifecycleCommand command, String stepCode);

    @ActivityMethod
    void compensate(TenantLifecycleCommand command, String stepCode, String reason);

    @ActivityMethod
    void fail(TenantLifecycleCommand command, String reason);
}
