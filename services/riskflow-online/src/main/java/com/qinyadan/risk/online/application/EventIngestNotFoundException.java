package com.qinyadan.risk.online.application;

public class EventIngestNotFoundException extends RuntimeException {
    public EventIngestNotFoundException() {
        super("event ingest record was not found");
    }
}
