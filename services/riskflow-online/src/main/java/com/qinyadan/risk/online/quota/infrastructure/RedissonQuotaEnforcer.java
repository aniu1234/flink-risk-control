package com.qinyadan.risk.online.quota.infrastructure;

import com.qinyadan.risk.contracts.decision.DecisionRequest;
import com.qinyadan.risk.online.quota.application.QuotaEnforcer;
import com.qinyadan.risk.online.quota.application.QuotaExceededException;
import com.qinyadan.risk.online.quota.domain.QuotaPolicy;
import com.qinyadan.risk.platform.redis.RedisClient;
import java.time.Duration;
import java.time.YearMonth;
import java.time.ZoneOffset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class RedissonQuotaEnforcer implements QuotaEnforcer {
    private static final Logger log = LoggerFactory.getLogger(RedissonQuotaEnforcer.class);
    private final RedisClient redisClient;

    public RedissonQuotaEnforcer(RedisClient redisClient) {
        this.redisClient = redisClient;
    }

    @Override
    public void consume(DecisionRequest request, QuotaPolicy policy) {
        if (policy == null || policy.unlimitedPolicy()) return;
        YearMonth period = YearMonth.now(ZoneOffset.UTC);
        long ttl =
                Math.max(
                        60L,
                        Duration.between(
                                                java.time.Instant.now(),
                                                period.plusMonths(1)
                                                        .atDay(1)
                                                        .atStartOfDay()
                                                        .toInstant(ZoneOffset.UTC))
                                        .toSeconds()
                                + 86400L);
        long used;
        try {
            used =
                    redisClient.incrementWithExpiry(
                            QuotaRedisKeys.counter(request, policy.metricCode(), period.toString()),
                            1L,
                            ttl);
        } catch (RuntimeException failure) {
            if (policy.failOpen()) {
                log.warn(
                        "Quota store unavailable, fail-open applied: tenantId={}, appId={}, metricCode={}",
                        request.getTenantId(),
                        request.getAppId(),
                        policy.metricCode());
                return;
            }
            throw new IllegalStateException("quota store is unavailable", failure);
        }
        if (policy.softThresholdReached(used)
                && (used == policy.softLimit() || used == policy.hardLimit())) {
            log.warn(
                    "Quota threshold reached: tenantId={}, appId={}, metricCode={}, used={}, hardLimit={}",
                    request.getTenantId(),
                    request.getAppId(),
                    policy.metricCode(),
                    used,
                    policy.hardLimit());
        }
        if (policy.rejects(used))
            throw new QuotaExceededException(
                    policy.metricCode(), policy.limitType(), used, policy.hardLimit(), ttl);
    }
}
