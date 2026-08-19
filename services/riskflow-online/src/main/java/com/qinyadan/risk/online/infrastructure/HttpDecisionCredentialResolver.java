package com.qinyadan.risk.online.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.credential.CredentialResolveRequest;
import com.qinyadan.risk.contracts.credential.CredentialScope;
import com.qinyadan.risk.online.application.DecisionAuthenticationException;
import com.qinyadan.risk.online.application.DecisionCredentialResolver;
import com.qinyadan.risk.platform.redis.RedisClient;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class HttpDecisionCredentialResolver implements DecisionCredentialResolver {
    private final ObjectMapper objectMapper;
    private final RedisClient redisClient;
    private final HttpClient httpClient;
    private final String resolveUrl;
    private final String serviceAssertion;
    private final Duration requestTimeout;
    private final long cacheTtlSeconds;
    private final long lockWaitMillis;
    private final long lockLeaseMillis;

    public HttpDecisionCredentialResolver(
            ObjectMapper objectMapper,
            RedisClient redisClient,
            @Value("${riskflow.control-base-url:http://localhost:8080}") String controlBaseUrl,
            @Value("${riskflow.credential-resolver.service-assertion:}") String serviceAssertion,
            @Value("${riskflow.credential-resolver.timeout-ms:500}") long timeoutMillis,
            @Value("${riskflow.credential-resolver.cache-ttl-seconds:5}") long cacheTtlSeconds,
            @Value("${riskflow.credential-resolver.lock-wait-ms:300}") long lockWaitMillis,
            @Value("${riskflow.credential-resolver.lock-lease-ms:2000}") long lockLeaseMillis) {
        this.objectMapper = objectMapper;
        this.redisClient = redisClient;
        this.requestTimeout = Duration.ofMillis(positive(timeoutMillis, "resolver timeout"));
        this.httpClient = HttpClient.newBuilder().connectTimeout(requestTimeout).build();
        this.resolveUrl = stripTrailingSlash(controlBaseUrl) + "/internal/v1/credentials/resolve";
        this.serviceAssertion = serviceAssertion;
        this.cacheTtlSeconds = positive(cacheTtlSeconds, "credential cache TTL");
        this.lockWaitMillis = nonNegative(lockWaitMillis, "credential lock wait");
        this.lockLeaseMillis = positive(lockLeaseMillis, "credential lock lease");
    }

    @Override
    public CredentialScope resolve(String keyId, String clientSecret) {
        String cacheKey = CredentialCacheKeys.scope(keyId, clientSecret);
        CredentialScope cached = read(cacheKey);
        if (cached != null) return cached;
        return redisClient.withLock(
                CredentialCacheKeys.lock(keyId, clientSecret),
                lockWaitMillis,
                lockLeaseMillis,
                () -> {
                    CredentialScope lockedCached = read(cacheKey);
                    if (lockedCached != null) return lockedCached;
                    CredentialScope resolved = callControl(keyId, clientSecret);
                    redisClient.setWithTTL(cacheKey, write(resolved), cacheTtlSeconds);
                    return resolved;
                });
    }

    private CredentialScope callControl(String keyId, String clientSecret) {
        if (serviceAssertion == null || serviceAssertion.length() < 32) {
            throw new IllegalStateException(
                    "internal credential resolver assertion is not configured");
        }
        try {
            HttpRequest request =
                    HttpRequest.newBuilder(URI.create(resolveUrl))
                            .timeout(requestTimeout)
                            .header("Content-Type", "application/json")
                            .header("X-RiskFlow-Service-Assertion", serviceAssertion)
                            .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                            objectMapper.writeValueAsString(
                                                    new CredentialResolveRequest(
                                                            keyId, clientSecret))))
                            .build();
            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 401)
                throw new DecisionAuthenticationException("credential is invalid");
            if (response.statusCode() != 200) {
                throw new IllegalStateException(
                        "credential resolver returned HTTP " + response.statusCode());
            }
            return objectMapper.readValue(response.body(), CredentialScope.class);
        } catch (DecisionAuthenticationException rejected) {
            throw rejected;
        } catch (Exception failure) {
            if (failure instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalStateException("credential resolver is unavailable", failure);
        }
    }

    private CredentialScope read(String key) {
        String value = redisClient.get(key);
        if (value == null) return null;
        try {
            return objectMapper.readValue(value, CredentialScope.class);
        } catch (JsonProcessingException invalidCache) {
            redisClient.delete(key);
            throw new IllegalStateException("cached credential scope is invalid", invalidCache);
        }
    }

    private String write(CredentialScope scope) {
        try {
            return objectMapper.writeValueAsString(scope);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("credential scope cannot be serialized", failure);
        }
    }

    private static String stripTrailingSlash(String value) {
        return value != null && value.endsWith("/")
                ? value.substring(0, value.length() - 1)
                : value;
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
