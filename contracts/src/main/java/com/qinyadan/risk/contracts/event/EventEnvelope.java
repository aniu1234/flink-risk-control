package com.qinyadan.risk.contracts.event;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Versioned event envelope shared by ingestion, Flink and replay paths. */
public class EventEnvelope implements Serializable {
    private static final long serialVersionUID = 1L;

    private String eventId;
    private String tenantId;
    private String workspaceId;
    private String appId;
    private String environment;
    private String requestId;
    private String traceId;
    private String correlationId;
    private String subjectType = "USER";
    private String subjectId;
    private String eventType;
    private String schemaVersion;
    private long occurredAt;
    private Map<String, Object> payload = new LinkedHashMap<>();
    private Map<String, String> headers = new LinkedHashMap<>();

    public EventEnvelope() {}

    public EventEnvelope(
            String eventId,
            String tenantId,
            String workspaceId,
            String appId,
            String environment,
            String subjectId,
            String eventType,
            String schemaVersion,
            long occurredAt,
            Map<String, Object> payload) {
        this.eventId = eventId;
        this.tenantId = tenantId;
        this.workspaceId = workspaceId;
        this.appId = appId;
        this.environment = environment;
        this.subjectId = subjectId;
        this.eventType = eventType;
        this.schemaVersion = schemaVersion;
        this.occurredAt = occurredAt;
        if (payload != null) {
            this.payload.putAll(payload);
        }
    }

    public void validate() {
        List<EventValidationError> errors =
                EventEnvelopeValidator.validate(this, System.currentTimeMillis());
        if (!errors.isEmpty()) throw new IllegalArgumentException(errors.get(0).message());
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getEnvironment() {
        return environment;
    }

    public void setEnvironment(String environment) {
        this.environment = environment;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    public String getSubjectType() {
        return subjectType;
    }

    public void setSubjectType(String subjectType) {
        this.subjectType = subjectType;
    }

    public String getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(String subjectId) {
        this.subjectId = subjectId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getSchemaVersion() {
        return schemaVersion;
    }

    public void setSchemaVersion(String schemaVersion) {
        this.schemaVersion = schemaVersion;
    }

    public long getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(long occurredAt) {
        this.occurredAt = occurredAt;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public void setPayload(Map<String, Object> payload) {
        this.payload = payload == null ? new LinkedHashMap<>() : new LinkedHashMap<>(payload);
    }

    public Map<String, String> getHeaders() {
        return headers;
    }

    public void setHeaders(Map<String, String> headers) {
        this.headers = headers == null ? new LinkedHashMap<>() : new LinkedHashMap<>(headers);
    }
}
