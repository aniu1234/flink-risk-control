package com.qinyadan.risk.control.entitlement.api;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class QuotaRequests {
    private QuotaRequests() {}

    public record CreatePlanVersion(
            String planCode,
            String planName,
            String planVersion,
            String versionName,
            String billingCycle,
            BigDecimal baseFee,
            String currency,
            Integer trialDays,
            Long includedDecisions,
            Long includedEvents,
            Integer maxQps,
            Integer maxApps,
            Integer maxEnvironments,
            Integer maxWorkspaces,
            String limitType,
            String featureFlagsJson,
            String releaseNotes,
            LocalDateTime effectiveFrom,
            String versionReason) {}

    public record UpsertOverride(
            String entitlementCode,
            String scopeType,
            String workspaceId,
            String appId,
            String environmentId,
            String limitType,
            BigDecimal softLimit,
            BigDecimal hardLimit,
            Boolean toggleValue,
            LocalDateTime effectiveFrom,
            LocalDateTime effectiveTo,
            String overrideValueJson,
            String changeReason) {}
}
