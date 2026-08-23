package com.qinyadan.risk.streaming.runtime;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/** Immutable streaming snapshot prepared and activated through the release command stream. */
public record StreamingRuntimeSnapshot(
        RuntimeScopeKey scope,
        String releaseId,
        String snapshotId,
        long version,
        String failPolicy,
        String staticFailAction,
        List<StreamingRuleSpec> rules)
        implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    public StreamingRuntimeSnapshot {
        rules = rules == null ? List.of() : List.copyOf(rules);
    }
}
