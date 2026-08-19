package com.qinyadan.risk.online.application;

import com.qinyadan.risk.contracts.credential.CredentialScope;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.contracts.event.EventIngestCommand;
import com.qinyadan.risk.contracts.event.EventIngestReceipt;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EventIngestApplicationService {
    private final EventIngestGateway gateway;

    public EventIngestReceipt ingest(EventEnvelope event) {
        return gateway.record(new EventIngestCommand(event, "API"));
    }

    public EventIngestReceipt find(CredentialScope scope, String eventId) {
        if (eventId == null || eventId.isBlank())
            throw new IllegalArgumentException("eventId must not be blank");
        return gateway.find(scope, eventId);
    }

    public EventIngestReceipt replay(String eventId, EventEnvelope event) {
        if (eventId == null || eventId.isBlank())
            throw new IllegalArgumentException("eventId must not be blank");
        if (event.getEventId() != null
                && !event.getEventId().isBlank()
                && !eventId.equals(event.getEventId())) {
            throw new IllegalArgumentException("path eventId does not match request eventId");
        }
        event.setEventId(eventId);
        return gateway.replay(new EventIngestCommand(event, "REPLAY"));
    }
}
