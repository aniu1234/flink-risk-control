package com.qinyadan.risk.online.feature;

import com.qinyadan.risk.contracts.decision.DecisionRequest;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Port for tenant-scoped online feature reads. */
public interface OnlineFeatureAdapter {
    FeatureSnapshot fetch(DecisionRequest request, Set<String> featureNames, long timeoutMillis);

    record FeatureSnapshot(Map<String, Object> features, String version, long updatedAt) {
        public FeatureSnapshot {
            features =
                    features == null
                            ? Map.of()
                            : Collections.unmodifiableMap(new LinkedHashMap<>(features));
        }
    }
}
