package com.qinyadan.risk.online.quota.domain;

import java.util.Set;

public record QuotaPolicy(
        String metricCode,
        String period,
        String limitType,
        Long softLimit,
        Long hardLimit,
        boolean failOpen) {
    private static final Set<String> TYPES =
            Set.of("UNLIMITED", "SOFT", "HARD", "THROTTLE", "OBSERVE");

    public QuotaPolicy {
        metricCode =
                metricCode == null || metricCode.isBlank() ? "decision.sync.request" : metricCode;
        period = period == null || period.isBlank() ? "MONTH" : period.toUpperCase();
        limitType =
                limitType == null || limitType.isBlank() ? "UNLIMITED" : limitType.toUpperCase();
        if (!TYPES.contains(limitType))
            throw new IllegalArgumentException("quota limit type is invalid");
        if (softLimit != null && softLimit < 0)
            throw new IllegalArgumentException("soft limit must not be negative");
        if (hardLimit != null && hardLimit < 0)
            throw new IllegalArgumentException("hard limit must not be negative");
        if (softLimit != null && hardLimit != null && softLimit > hardLimit)
            throw new IllegalArgumentException("soft limit must not exceed hard limit");
    }

    public static QuotaPolicy unlimited() {
        return new QuotaPolicy("decision.sync.request", "MONTH", "UNLIMITED", null, null, true);
    }

    public boolean unlimitedPolicy() {
        return "UNLIMITED".equals(limitType) || hardLimit == null;
    }

    public boolean softThresholdReached(long used) {
        return softLimit != null && used >= softLimit;
    }

    public boolean rejects(long used) {
        return !unlimitedPolicy()
                && used > hardLimit
                && ("HARD".equals(limitType) || "THROTTLE".equals(limitType));
    }
}
