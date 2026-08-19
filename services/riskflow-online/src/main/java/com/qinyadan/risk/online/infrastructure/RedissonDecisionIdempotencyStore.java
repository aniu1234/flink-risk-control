package com.qinyadan.risk.online.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.DecisionRequest;
import com.qinyadan.risk.contracts.decision.DecisionResponse;
import com.qinyadan.risk.online.application.DecisionIdempotencyStore;
import com.qinyadan.risk.platform.redis.RedisClient;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Redisson-backed adapter. The application layer never accesses Redis directly. */
@Component
public class RedissonDecisionIdempotencyStore implements DecisionIdempotencyStore {
    private final ObjectMapper objectMapper;
    private final RedisClient redisClient;
    private final long resultTtlSeconds;
    private final long lockWaitMillis;
    private final long lockLeaseMillis;

    public RedissonDecisionIdempotencyStore(
            ObjectMapper objectMapper,
            RedisClient redisClient,
            @Value("${riskflow.idempotency.result-ttl-seconds:86400}") long resultTtlSeconds,
            @Value("${riskflow.idempotency.lock-wait-ms:300}") long lockWaitMillis,
            @Value("${riskflow.idempotency.lock-lease-ms:5000}") long lockLeaseMillis) {
        this.objectMapper = objectMapper;
        this.redisClient = redisClient;
        this.resultTtlSeconds = positive(resultTtlSeconds, "result TTL");
        this.lockWaitMillis = nonNegative(lockWaitMillis, "lock wait");
        this.lockLeaseMillis = positive(lockLeaseMillis, "lock lease");
    }

    @Override
    public DecisionResponse executeOnce(
            DecisionRequest request, Supplier<DecisionResponse> decision) {
        String resultKey = DecisionRedisKeys.result(request);
        DecisionResponse cached = read(resultKey);
        if (cached != null) return cached;
        return redisClient.withLock(
                DecisionRedisKeys.lock(request),
                lockWaitMillis,
                lockLeaseMillis,
                () -> {
                    DecisionResponse lockedCached = read(resultKey);
                    if (lockedCached != null) return lockedCached;
                    DecisionResponse response = decision.get();
                    redisClient.setWithTTL(resultKey, write(response), resultTtlSeconds);
                    return response;
                });
    }

    private DecisionResponse read(String key) {
        String value = redisClient.get(key);
        if (value == null) return null;
        try {
            return objectMapper.readValue(value, DecisionResponse.class);
        } catch (JsonProcessingException invalidCache) {
            redisClient.delete(key);
            throw new IllegalStateException("cached decision response is invalid", invalidCache);
        }
    }

    private String write(DecisionResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("decision response cannot be serialized", failure);
        }
    }

    private static long positive(long value, String name) {
        if (value <= 0) throw new IllegalArgumentException(name + " must be positive");
        return value;
    }

    private static long nonNegative(long value, String name) {
        if (value < 0) throw new IllegalArgumentException(name + " must not be negative");
        return value;
    }
}
