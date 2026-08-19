package com.qinyadan.risk.control.entitlement.api;

import java.time.LocalDateTime;
import java.util.List;

public final class UsageViews {
    private UsageViews() {}

    public record UsageMetricView(
            String metricCode,
            String metricName,
            String unit,
            long used,
            Long limit,
            Long remaining,
            double usageRatio,
            long forecast,
            Integer thresholdPercent,
            String limitType) {}

    public record UsageSummaryView(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String period,
            String planCode,
            String planVersion,
            String subscriptionStatus,
            LocalDateTime effectiveTo,
            List<UsageMetricView> metrics) {
        public UsageSummaryView {
            metrics = metrics == null ? List.of() : List.copyOf(metrics);
        }
    }
}
