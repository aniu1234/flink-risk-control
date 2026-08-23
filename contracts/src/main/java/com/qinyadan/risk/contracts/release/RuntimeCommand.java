package com.qinyadan.risk.contracts.release;

import java.io.Serial;
import java.io.Serializable;

public record RuntimeCommand(String eventKey, String eventType, String payloadJson)
        implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
}
