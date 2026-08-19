package com.qinyadan.risk.control.tenant.domain;

import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleCommand;

public interface TenantLifecycleWorkflowGateway {
    boolean enabled();

    String start(TenantLifecycleCommand command);
}
