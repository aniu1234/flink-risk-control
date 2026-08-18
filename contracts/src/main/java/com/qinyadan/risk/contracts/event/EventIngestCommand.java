package com.qinyadan.risk.contracts.event;

public record EventIngestCommand(EventEnvelope event, String sourceSystem) {
}
