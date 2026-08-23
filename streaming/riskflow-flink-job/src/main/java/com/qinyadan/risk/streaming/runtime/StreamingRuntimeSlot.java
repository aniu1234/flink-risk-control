package com.qinyadan.risk.streaming.runtime;

import java.io.Serial;
import java.io.Serializable;

/** Checkpointed two-phase slot. Active is retained until a newer prepared snapshot activates. */
public record StreamingRuntimeSlot(
        StreamingRuntimeSnapshot active, StreamingRuntimeSnapshot prepared)
        implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    public static StreamingRuntimeSlot empty() {
        return new StreamingRuntimeSlot(null, null);
    }
}
