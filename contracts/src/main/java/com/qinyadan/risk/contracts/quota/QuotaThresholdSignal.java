package com.qinyadan.risk.contracts.quota;

public record QuotaThresholdSignal(
        String schemaVersion,
        String signalId,
        String tenantId,
        String workspaceId,
        String appId,
        String environment,
        String metricCode,
        String period,
        int thresholdPercent,
        long used,
        long limit,
        long occurredAt) {
    public QuotaThresholdSignal {
        if (!"quota-threshold.v1".equals(schemaVersion))
            throw new IllegalArgumentException("unsupported quota signal schema");
        if (tenantId == null || tenantId.isBlank() || appId == null || appId.isBlank()) {
            throw new IllegalArgumentException("quota signal scope must not be blank");
        }
        if (thresholdPercent <= 0 || used < 0 || limit < 0)
            throw new IllegalArgumentException("quota signal values are invalid");
    }
}
