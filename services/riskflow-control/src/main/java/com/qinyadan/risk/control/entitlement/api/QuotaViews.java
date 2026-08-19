package com.qinyadan.risk.control.entitlement.api;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class QuotaViews {
    private QuotaViews() {}

    public record PlanVersionView(
            String planId,
            String planVersionId,
            String planCode,
            String planName,
            String planVersion,
            String billingCycle,
            BigDecimal baseFee,
            String currency,
            Integer trialDays,
            Long includedDecisions,
            Long includedEvents,
            Integer maxQps,
            String limitType,
            String status,
            String featureFlagsJson,
            LocalDateTime effectiveFrom) {}

    public record TenantQuotaView(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String subscriptionId,
            String subscriptionStatus,
            String planCode,
            String planVersion,
            String metricCode,
            String period,
            String limitType,
            Long softLimit,
            Long hardLimit,
            Integer maxQps,
            boolean failOpen,
            Integer snapshotVersion,
            LocalDateTime effectiveTo) {}

    public record TenantEntitlementOverrideView(
            String tenantEntitlementId,
            String tenantId,
            String entitlementCode,
            String metricCode,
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
            String changeReason,
            String status,
            String approvedBy,
            LocalDateTime approvedAt) {}
}
