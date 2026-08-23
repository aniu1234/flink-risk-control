package com.qinyadan.risk.streaming.runtime;

import java.io.Serial;
import java.io.Serializable;

public record DecodedRuntimeCommand(
        String eventType, StreamingRuntimeSnapshot snapshot, String eventKey, boolean rollback)
        implements Serializable {
    @Serial private static final long serialVersionUID = 1L;

    public boolean activate() {
        return "CONFIG_ACTIVATE_REQUESTED".equals(eventType)
                || "CONFIG_ROLLBACK_REQUESTED".equals(eventType);
    }
}
