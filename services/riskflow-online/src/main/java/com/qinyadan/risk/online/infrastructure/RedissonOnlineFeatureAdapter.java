package com.qinyadan.risk.online.infrastructure;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.DecisionRequest;
import com.qinyadan.risk.online.feature.FeatureUnavailableException;
import com.qinyadan.risk.online.feature.OnlineFeatureAdapter;
import com.qinyadan.risk.platform.redis.RedisClient;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Redisson-backed online feature adapter. Values use a versioned JSON envelope. */
@Component
public class RedissonOnlineFeatureAdapter implements OnlineFeatureAdapter {
    private static final TypeReference<Map<String, Object>> FEATURE_MAP = new TypeReference<>() {};

    private final RedisClient redisClient;
    private final ObjectMapper objectMapper;
    private final long maxAgeMillis;

    public RedissonOnlineFeatureAdapter(
            RedisClient redisClient,
            ObjectMapper objectMapper,
            @Value("${riskflow.features.max-age-ms:300000}") long maxAgeMillis) {
        if (maxAgeMillis <= 0)
            throw new IllegalArgumentException("feature max age must be positive");
        this.redisClient = redisClient;
        this.objectMapper = objectMapper;
        this.maxAgeMillis = maxAgeMillis;
    }

    @Override
    public FeatureSnapshot fetch(
            DecisionRequest request, Set<String> featureNames, long timeoutMillis) {
        if (featureNames == null || featureNames.isEmpty()) {
            return new FeatureSnapshot(Map.of(), "request", System.currentTimeMillis());
        }
        try {
            String payload =
                    redisClient.getString(DecisionRedisKeys.features(request), timeoutMillis);
            if (payload == null || payload.isBlank())
                throw new FeatureUnavailableException("FEATURES_MISSING");
            JsonNode root = objectMapper.readTree(payload);
            String version = root.path("version").asText();
            long updatedAt = root.path("updatedAt").asLong();
            if (version.isBlank() || updatedAt <= 0)
                throw new FeatureUnavailableException("FEATURE_ENVELOPE_INVALID");
            if (System.currentTimeMillis() - updatedAt > maxAgeMillis) {
                throw new FeatureUnavailableException("FEATURES_STALE");
            }
            JsonNode featureNode = root.path("features");
            if (!featureNode.isObject())
                throw new FeatureUnavailableException("FEATURE_ENVELOPE_INVALID");
            Map<String, Object> available = objectMapper.convertValue(featureNode, FEATURE_MAP);
            Map<String, Object> selected = new LinkedHashMap<>();
            for (String name : featureNames) {
                if (!available.containsKey(name))
                    throw new FeatureUnavailableException("FEATURES_INCOMPLETE");
                selected.put(name, available.get(name));
            }
            return new FeatureSnapshot(selected, version, updatedAt);
        } catch (FeatureUnavailableException knownFailure) {
            throw knownFailure;
        } catch (Exception infrastructureFailure) {
            throw new FeatureUnavailableException(
                    "FEATURE_STORE_UNAVAILABLE", infrastructureFailure);
        }
    }
}
