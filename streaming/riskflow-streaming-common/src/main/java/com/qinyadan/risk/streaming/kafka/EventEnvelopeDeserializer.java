package com.qinyadan.risk.streaming.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import java.io.IOException;
import org.apache.flink.api.common.serialization.DeserializationSchema;
import org.apache.flink.api.common.typeinfo.TypeInformation;

/** Deserializes the trusted, versioned ingestion envelope consumed by the SaaS Flink pipeline. */
public final class EventEnvelopeDeserializer implements DeserializationSchema<EventEnvelope> {
    private static final long serialVersionUID = 1L;
    private transient ObjectMapper objectMapper;

    @Override
    public EventEnvelope deserialize(byte[] message) throws IOException {
        EventEnvelope event = mapper().readValue(message, EventEnvelope.class);
        event.validate();
        return event;
    }

    @Override
    public boolean isEndOfStream(EventEnvelope nextElement) {
        return false;
    }

    @Override
    public TypeInformation<EventEnvelope> getProducedType() {
        return TypeInformation.of(EventEnvelope.class);
    }

    private ObjectMapper mapper() {
        if (objectMapper == null) objectMapper = new ObjectMapper();
        return objectMapper;
    }
}
