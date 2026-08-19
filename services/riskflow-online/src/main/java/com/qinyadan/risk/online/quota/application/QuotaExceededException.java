package com.qinyadan.risk.online.quota.application;

import lombok.Getter;

@Getter
public class QuotaExceededException extends RuntimeException {
    private final String metricCode;
    private final String policy;
    private final long used;
    private final long limit;
    private final long retryAfterSeconds;

    public QuotaExceededException(
            String metricCode, String policy, long used, long limit, long retryAfterSeconds) {
        super("quota exceeded for " + metricCode);
        this.metricCode = metricCode;
        this.policy = policy;
        this.used = used;
        this.limit = limit;
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
