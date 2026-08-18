package com.qinyadan.risk.control.eventing.application;

public class EventIngestConflictException extends RuntimeException {
    public EventIngestConflictException(String message) {
        super(message);
    }
}
