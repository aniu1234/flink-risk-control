package com.qinyadan.risk.control.tenant.api;

import java.util.List;

/**
 * Atomic trial onboarding request. Workspace and environments are optional and receive safe
 * defaults.
 */
public record TenantOnboardingRequest(
        CreateTenantRequest tenant,
        CreateWorkspaceRequest workspace,
        CreateApplicationRequest application,
        List<CreateEnvironmentRequest> environments) {}
