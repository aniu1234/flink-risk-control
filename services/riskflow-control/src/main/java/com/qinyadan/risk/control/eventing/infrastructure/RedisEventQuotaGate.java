package com.qinyadan.risk.control.eventing.infrastructure;

import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.control.entitlement.api.QuotaViews.TenantQuotaView;
import com.qinyadan.risk.control.entitlement.application.QuotaEntitlementApplicationService;
import com.qinyadan.risk.control.eventing.application.EventQuotaExceededException;
import com.qinyadan.risk.control.eventing.application.EventQuotaGate;
import com.qinyadan.risk.platform.redis.RedisClient;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Component;

@Component
public class RedisEventQuotaGate implements EventQuotaGate {
    private static final long POLICY_CACHE_MILLIS = 30_000L;
    private final RedisClient redisClient;
    private final QuotaEntitlementApplicationService entitlementService;
    private final ConcurrentMap<ScopeKey, CachedPolicy> policies = new ConcurrentHashMap<>();

    public RedisEventQuotaGate(
            RedisClient redisClient, QuotaEntitlementApplicationService entitlementService) {
        this.redisClient = redisClient;
        this.entitlementService = entitlementService;
    }

    @Override
    public Reservation consume(EventEnvelope event) {
        TenantQuotaView policy = policy(event);
        if ("UNLIMITED".equals(policy.limitType()) || policy.hardLimit() == null)
            return Reservation.unlimited();
        YearMonth period = YearMonth.now(ZoneOffset.UTC);
        long ttl = ttl(period);
        String counterKey =
                "rf:{" + segment(event.getTenantId()) + "}:quota:event.ingested:" + period;
        String dedupeKey =
                "rf:{"
                        + segment(event.getTenantId())
                        + "}:quota-dedupe:event.ingested:"
                        + period
                        + ":"
                        + segment(event.getEventId());
        RedisClient.CounterConsumption counter;
        try {
            counter = redisClient.consumeOnceWithExpiry(counterKey, dedupeKey, 1L, ttl);
        } catch (RuntimeException failure) {
            if (policy.failOpen()) return Reservation.unlimited();
            throw new IllegalStateException("event quota store is unavailable", failure);
        }
        long used = counter.value();
        if (counter.consumed()
                && used > policy.hardLimit()
                && ("HARD".equals(policy.limitType()) || "THROTTLE".equals(policy.limitType()))) {
            redisClient.releaseOnce(counterKey, dedupeKey, 1L);
            throw new EventQuotaExceededException(
                    policy.metricCode(), policy.limitType(), used, policy.hardLimit(), ttl);
        }
        Integer threshold =
                counter.consumed() ? crossedThreshold(used - 1L, used, policy.hardLimit()) : null;
        return new Reservation(
                counter.consumed(),
                counterKey,
                dedupeKey,
                policy.metricCode(),
                period.toString(),
                policy.limitType(),
                used,
                policy.hardLimit(),
                threshold);
    }

    @Override
    public void release(Reservation reservation) {
        if (reservation != null && reservation.consumed()) {
            redisClient.releaseOnce(reservation.counterKey(), reservation.dedupeKey(), 1L);
        }
    }

    private TenantQuotaView policy(EventEnvelope event) {
        ScopeKey key =
                new ScopeKey(
                        event.getTenantId(),
                        event.getWorkspaceId(),
                        event.getAppId(),
                        event.getEnvironment());
        long now = System.currentTimeMillis();
        CachedPolicy cached = policies.get(key);
        if (cached != null && cached.expiresAt() > now) return cached.policy();
        TenantQuotaView loaded =
                entitlementService.resolveEvent(
                        key.tenantId(), key.workspaceId(), key.appId(), key.environmentId());
        policies.put(key, new CachedPolicy(loaded, now + POLICY_CACHE_MILLIS));
        return loaded;
    }

    static Integer crossedThreshold(long previous, long used, long limit) {
        if (limit <= 0) return used > 0 ? 100 : null;
        for (int threshold : new int[] {70, 85, 100}) {
            if (previous * 100L < limit * threshold && used * 100L >= limit * threshold)
                return threshold;
        }
        return null;
    }

    private static long ttl(YearMonth period) {
        return Math.max(
                60L,
                Duration.between(
                                        Instant.now(),
                                        period.plusMonths(1)
                                                .atDay(1)
                                                .atStartOfDay()
                                                .toInstant(ZoneOffset.UTC))
                                .toSeconds()
                        + 86400L);
    }

    private static String segment(String value) {
        if (value == null || value.isBlank() || !value.matches("[A-Za-z0-9._-]+"))
            throw new IllegalArgumentException("invalid quota key segment");
        return value;
    }

    private record ScopeKey(
            String tenantId, String workspaceId, String appId, String environmentId) {}

    private record CachedPolicy(TenantQuotaView policy, long expiresAt) {}
}
