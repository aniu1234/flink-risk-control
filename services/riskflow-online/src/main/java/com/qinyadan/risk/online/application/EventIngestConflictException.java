package com.qinyadan.risk.online.application;

public class EventIngestConflictException extends RuntimeException {
    public EventIngestConflictException() {
        super("event cannot be replayed from its current state");
    }
}
