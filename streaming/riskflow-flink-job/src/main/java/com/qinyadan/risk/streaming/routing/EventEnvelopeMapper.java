package com.qinyadan.risk.streaming.routing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.event.ActivityEvent;
import com.qinyadan.risk.contracts.event.Event;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.contracts.event.LoginEvent;
import com.qinyadan.risk.contracts.event.OrderEvent;
import java.util.Locale;
import java.util.Set;
import org.apache.flink.api.common.functions.MapFunction;

/** Maps a trusted envelope payload to the strongly typed event used by the standard CEP library. */
public final class EventEnvelopeMapper implements MapFunction<EventEnvelope, Event> {
    private static final long serialVersionUID = 1L;
    private static final Set<String> SUPPORTED = Set.of("LOGIN", "ORDER", "ACTIVITY");
    private transient ObjectMapper objectMapper;

    public EventEnvelopeMapper() {
        this(new ObjectMapper());
    }

    EventEnvelopeMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Event map(EventEnvelope envelope) {
        envelope.validate();
        String eventType = envelope.getEventType().trim().toUpperCase(Locale.ROOT);
        if (!SUPPORTED.contains(eventType)) {
            throw new IllegalArgumentException("unsupported streaming eventType: " + eventType);
        }
        Event event =
                switch (eventType) {
                    case "LOGIN" -> mapper().convertValue(envelope.getPayload(), LoginEvent.class);
                    case "ORDER" -> mapper().convertValue(envelope.getPayload(), OrderEvent.class);
                    case "ACTIVITY" ->
                            mapper().convertValue(envelope.getPayload(), ActivityEvent.class);
                    default -> throw new IllegalStateException("unreachable event type");
                };
        event.setTenantId(envelope.getTenantId());
        event.setWorkspaceId(envelope.getWorkspaceId());
        event.setAppId(envelope.getAppId());
        event.setEnvironment(envelope.getEnvironment());
        event.setSubjectType(envelope.getSubjectType());
        event.setUserId(envelope.getSubjectId());
        event.setEventId(envelope.getEventId());
        event.setEventType(eventType);
        event.setTimestamp(envelope.getOccurredAt());
        event.setRequestId(envelope.getRequestId());
        event.setTraceId(envelope.getTraceId());
        envelope.getHeaders().forEach(event::setAttribute);
        return event;
    }

    private ObjectMapper mapper() {
        if (objectMapper == null) objectMapper = new ObjectMapper();
        return objectMapper;
    }
}
