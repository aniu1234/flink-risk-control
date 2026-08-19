package com.qinyadan.risk.online.quota.infrastructure;

import com.qinyadan.risk.contracts.decision.DecisionRequest;

final class QuotaRedisKeys {
    private QuotaRedisKeys() {}

    static String counter(DecisionRequest request, String metricCode, String period) {
        return "rf:{"
                + segment(request.getTenantId())
                + "}:quota:"
                + segment(metricCode)
                + ":"
                + segment(period);
    }

    private static String segment(String value) {
        if (value == null || value.isBlank() || !value.matches("[A-Za-z0-9._-]+"))
            throw new IllegalArgumentException("invalid quota key segment");
        return value;
    }
}
