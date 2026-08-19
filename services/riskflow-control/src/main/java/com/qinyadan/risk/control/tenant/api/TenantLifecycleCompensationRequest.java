package com.qinyadan.risk.control.tenant.api;

import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleCommand;

public record TenantLifecycleCompensationRequest(TenantLifecycleCommand command, String reason) { }
