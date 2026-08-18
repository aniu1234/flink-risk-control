package com.qinyadan.risk.contracts.event;

import java.util.List;

public record EventIngestReceipt(
        String eventId,
        String tenantId,
        String workspaceId,
        String appId,
        String environmentId,
        String eventType,
        String schemaVersion,
        String validationStatus,
        List<EventValidationError> validationErrors,
        boolean duplicate,
        boolean replayed,
        boolean replayable,
        long receivedAt
) {
    public EventIngestReceipt {
        validationErrors = validationErrors == null ? List.of() : List.copyOf(validationErrors);
    }
}
