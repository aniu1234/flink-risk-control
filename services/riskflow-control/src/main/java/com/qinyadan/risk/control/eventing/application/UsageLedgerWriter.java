package com.qinyadan.risk.control.eventing.application;

import com.qinyadan.risk.contracts.event.EventEnvelope;
import java.time.LocalDateTime;

@FunctionalInterface
public interface UsageLedgerWriter {
    void appendAcceptedEvent(EventEnvelope event, LocalDateTime acceptedAt);
}
