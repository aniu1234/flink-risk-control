package com.qinyadan.risk.control.eventing.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.contracts.event.EventEnvelopeValidator;
import com.qinyadan.risk.contracts.event.EventIngestCommand;
import com.qinyadan.risk.contracts.event.EventIngestReceipt;
import com.qinyadan.risk.contracts.event.EventValidationError;
import com.qinyadan.risk.contracts.quota.QuotaThresholdSignal;
import com.qinyadan.risk.control.eventing.infrastructure.EventIngestEntity;
import com.qinyadan.risk.control.eventing.infrastructure.EventIngestMapper;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventEntity;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventMapper;
import com.qinyadan.risk.platform.id.RiskIds;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventIngestApplicationService {
    private static final int MAX_PAYLOAD_BYTES = 65_536;
    private static final TypeReference<List<EventValidationError>> ERRORS =
            new TypeReference<>() {};

    private final EventIngestMapper mapper;
    private final OutboxEventMapper outboxMapper;
    private final ObjectMapper objectMapper;
    private final EventQuotaGate quotaGate;
    private final UsageLedgerWriter usageLedgerWriter;

    public EventIngestApplicationService(
            EventIngestMapper mapper, OutboxEventMapper outboxMapper, ObjectMapper objectMapper) {
        this(mapper, outboxMapper, objectMapper, EventQuotaGate.noop(), (event, acceptedAt) -> {});
    }

    @Autowired
    public EventIngestApplicationService(
            EventIngestMapper mapper,
            OutboxEventMapper outboxMapper,
            ObjectMapper objectMapper,
            EventQuotaGate quotaGate,
            UsageLedgerWriter usageLedgerWriter) {
        this.mapper = mapper;
        this.outboxMapper = outboxMapper;
        this.objectMapper = objectMapper;
        this.quotaGate = quotaGate;
        this.usageLedgerWriter = usageLedgerWriter;
    }

    @Transactional
    public EventIngestReceipt record(EventIngestCommand command) {
        PreparedEvent prepared = prepare(command, false);
        EventIngestEntity existing =
                findByTenantEvent(prepared.event().getTenantId(), prepared.event().getEventId());
        if (existing != null) return duplicate(existing, prepared);
        EventIngestEntity entity = entity(prepared);
        EventQuotaGate.Reservation reservation =
                "OK".equals(entity.getValidationStatus())
                        ? quotaGate.consume(prepared.event())
                        : EventQuotaGate.Reservation.unlimited();
        try {
            mapper.insert(entity);
            if ("OK".equals(entity.getValidationStatus())) {
                usageLedgerWriter.appendAcceptedEvent(prepared.event(), entity.getReceivedAt());
                enqueue(prepared);
                enqueueQuotaSignal(prepared.event(), reservation, entity.getReceivedAt());
            }
            return receipt(entity, prepared.errors(), false, false);
        } catch (DuplicateKeyException race) {
            EventIngestEntity raced =
                    findByTenantEvent(
                            prepared.event().getTenantId(), prepared.event().getEventId());
            if (raced == null) throw race;
            return duplicate(raced, prepared);
        } catch (RuntimeException failure) {
            quotaGate.release(reservation);
            throw failure;
        }
    }

    @Transactional(readOnly = true)
    public Optional<EventIngestReceipt> find(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String eventId) {
        EventIngestEntity entity =
                mapper.selectOne(
                        new LambdaQueryWrapper<EventIngestEntity>()
                                .eq(EventIngestEntity::getTenantId, tenantId)
                                .eq(EventIngestEntity::getWorkspaceId, workspaceId)
                                .eq(EventIngestEntity::getAppId, appId)
                                .eq(EventIngestEntity::getEnvironmentId, environmentId)
                                .eq(EventIngestEntity::getEventId, eventId)
                                .last("LIMIT 1"));
        return Optional.ofNullable(entity)
                .map(value -> receipt(value, errors(value), false, false));
    }

    @Transactional
    public Optional<EventIngestReceipt> replay(EventIngestCommand command) {
        PreparedEvent prepared = prepare(command, true);
        EventEnvelope event = prepared.event();
        EventIngestEntity existing =
                mapper.selectOne(
                        new LambdaQueryWrapper<EventIngestEntity>()
                                .eq(EventIngestEntity::getTenantId, event.getTenantId())
                                .eq(EventIngestEntity::getWorkspaceId, event.getWorkspaceId())
                                .eq(EventIngestEntity::getAppId, event.getAppId())
                                .eq(EventIngestEntity::getEnvironmentId, event.getEnvironment())
                                .eq(EventIngestEntity::getEventId, event.getEventId())
                                .last("LIMIT 1"));
        if (existing == null) return Optional.empty();
        if (!List.of("INVALID", "REJECTED").contains(existing.getValidationStatus())) {
            throw new EventIngestConflictException(
                    "only invalid or rejected events can be replayed");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        EventQuotaGate.Reservation reservation =
                "OK".equals(prepared.status())
                        ? quotaGate.consume(event)
                        : EventQuotaGate.Reservation.unlimited();
        try {
            mapper.update(
                    null,
                    new LambdaUpdateWrapper<EventIngestEntity>()
                            .eq(EventIngestEntity::getTenantId, event.getTenantId())
                            .eq(EventIngestEntity::getEventId, event.getEventId())
                            .set(EventIngestEntity::getSourceSystem, "REPLAY")
                            .set(EventIngestEntity::getEventType, event.getEventType())
                            .set(EventIngestEntity::getSubjectType, event.getSubjectType())
                            .set(EventIngestEntity::getSubjectIdHash, subjectHash(event))
                            .set(EventIngestEntity::getEventTime, eventTime(event, now))
                            .set(EventIngestEntity::getReceivedAt, now)
                            .set(EventIngestEntity::getRequestId, event.getRequestId())
                            .set(EventIngestEntity::getTraceId, event.getTraceId())
                            .set(EventIngestEntity::getCorrelationId, event.getCorrelationId())
                            .set(EventIngestEntity::getEventSchemaCode, schemaCode(event))
                            .set(EventIngestEntity::getSchemaVersion, event.getSchemaVersion())
                            .set(EventIngestEntity::getPayloadHash, prepared.payloadHash())
                            .set(
                                    EventIngestEntity::getPayloadSizeBytes,
                                    (long) prepared.payloadBytes().length)
                            .set(EventIngestEntity::getDedupeKey, dedupeKey(event))
                            .set(EventIngestEntity::getValidationStatus, prepared.status())
                            .set(
                                    EventIngestEntity::getValidationErrorsJson,
                                    errorsJson(prepared.errors()))
                            .set(EventIngestEntity::getUpdatedAt, now)
                            .set(EventIngestEntity::getUpdatedBy, "event-replay"));
            EventIngestEntity replayed = entity(prepared);
            replayed.setSourceSystem("REPLAY");
            replayed.setReceivedAt(now);
            if ("OK".equals(prepared.status())) {
                usageLedgerWriter.appendAcceptedEvent(event, now);
                enqueue(prepared);
                enqueueQuotaSignal(event, reservation, now);
            }
            return Optional.of(receipt(replayed, prepared.errors(), false, true));
        } catch (RuntimeException failure) {
            quotaGate.release(reservation);
            throw failure;
        }
    }

    private PreparedEvent prepare(EventIngestCommand command, boolean replay) {
        if (command == null || command.event() == null)
            throw new IllegalArgumentException("event is required");
        EventEnvelope event = command.event();
        long now = System.currentTimeMillis();
        List<EventValidationError> errors =
                new ArrayList<>(EventEnvelopeValidator.validate(event, now));
        if (blank(event.getEventId())) event.setEventId(RiskIds.eventId());
        if (blank(event.getSubjectType())) event.setSubjectType("USER");
        byte[] payload = payload(event);
        if (payload.length > MAX_PAYLOAD_BYTES) {
            errors.add(
                    new EventValidationError(
                            "PAYLOAD_TOO_LARGE",
                            "payload",
                            "payload must not exceed " + MAX_PAYLOAD_BYTES + " bytes"));
        }
        String source = replay ? "REPLAY" : "API";
        if (!replay && command.sourceSystem() != null && !"API".equals(command.sourceSystem())) {
            throw new IllegalArgumentException("public event source must be API");
        }
        return new PreparedEvent(
                event,
                source,
                errors.isEmpty() ? "OK" : "INVALID",
                List.copyOf(errors),
                payload,
                sha256(payload));
    }

    private EventIngestReceipt duplicate(EventIngestEntity existing, PreparedEvent incoming) {
        assertSameScope(existing, incoming.event());
        List<EventValidationError> duplicateErrors =
                List.of(
                        new EventValidationError(
                                "DUPLICATE_EVENT",
                                "eventId",
                                "eventId was already ingested in this tenant scope"));
        if ("OK".equals(existing.getValidationStatus())) {
            LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
            mapper.update(
                    null,
                    new LambdaUpdateWrapper<EventIngestEntity>()
                            .eq(EventIngestEntity::getTenantId, existing.getTenantId())
                            .eq(EventIngestEntity::getEventId, existing.getEventId())
                            .set(EventIngestEntity::getValidationStatus, "DUPLICATE")
                            .set(
                                    EventIngestEntity::getValidationErrorsJson,
                                    errorsJson(duplicateErrors))
                            .set(EventIngestEntity::getUpdatedAt, now)
                            .set(EventIngestEntity::getUpdatedBy, "event-ingest"));
        }
        return new EventIngestReceipt(
                existing.getEventId(),
                existing.getTenantId(),
                existing.getWorkspaceId(),
                existing.getAppId(),
                existing.getEnvironmentId(),
                existing.getEventType(),
                existing.getSchemaVersion(),
                "DUPLICATE",
                duplicateErrors,
                true,
                false,
                false,
                epochMillis(existing.getReceivedAt()));
    }

    private EventIngestEntity entity(PreparedEvent prepared) {
        EventEnvelope event = prepared.event();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        EventIngestEntity entity = new EventIngestEntity();
        entity.setEventId(event.getEventId());
        entity.setTenantId(event.getTenantId());
        entity.setWorkspaceId(event.getWorkspaceId());
        entity.setAppId(event.getAppId());
        entity.setEnvironmentId(event.getEnvironment());
        entity.setSourceSystem(prepared.sourceSystem());
        entity.setEventType(event.getEventType());
        entity.setSubjectType(event.getSubjectType());
        entity.setSubjectIdHash(subjectHash(event));
        entity.setEventTime(eventTime(event, now));
        entity.setReceivedAt(now);
        entity.setRequestId(event.getRequestId());
        entity.setTraceId(event.getTraceId());
        entity.setCorrelationId(event.getCorrelationId());
        entity.setEventSchemaCode(schemaCode(event));
        entity.setSchemaVersion(event.getSchemaVersion());
        entity.setPayloadHash(prepared.payloadHash());
        entity.setPayloadSizeBytes((long) prepared.payloadBytes().length);
        entity.setDedupeKey(dedupeKey(event));
        entity.setIdempotentWindowMs(60_000);
        entity.setValidationStatus(prepared.status());
        entity.setValidationErrorsJson(errorsJson(prepared.errors()));
        entity.setRowStatus("ACTIVE");
        entity.setCreatedAt(now);
        entity.setCreatedBy("event-ingest");
        entity.setUpdatedAt(now);
        entity.setUpdatedBy("event-ingest");
        entity.setRowVersion(1L);
        return entity;
    }

    private void enqueue(PreparedEvent prepared) {
        EventEnvelope event = prepared.event();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String subjectHash = subjectHash(event);
        OutboxEventEntity outbox = new OutboxEventEntity();
        outbox.setOutboxId(RiskIds.outboxId());
        outbox.setTenantId(event.getTenantId());
        outbox.setAppId(event.getAppId());
        outbox.setEnvironmentId(event.getEnvironment());
        outbox.setAggregateType("EVENT_INGEST");
        outbox.setAggregateId(event.getEventId());
        outbox.setEventType("RISK_EVENT_INGESTED");
        outbox.setEventPayloadJson(eventJson(event));
        outbox.setEventKey(
                String.join(
                        "|",
                        event.getTenantId(),
                        event.getAppId(),
                        event.getEnvironment(),
                        subjectHash));
        outbox.setTopicHint("risk.event.ingest.v1");
        outbox.setStatus("READY");
        outbox.setSendCount(0);
        outbox.setMaxSendCount(10);
        outbox.setNextSendAt(now);
        outbox.setCreatedAt(now);
        outbox.setUpdatedAt(now);
        outbox.setCreatedBy("event-ingest");
        outbox.setUpdatedBy("event-ingest");
        outbox.setRowVersion(1L);
        outbox.setRequestId(event.getRequestId());
        outbox.setTraceId(event.getTraceId());
        outboxMapper.insert(outbox);
    }

    private void enqueueQuotaSignal(
            EventEnvelope event, EventQuotaGate.Reservation reservation, LocalDateTime acceptedAt) {
        if (reservation.thresholdPercent() == null || reservation.limit() == null) return;
        QuotaThresholdSignal signal =
                new QuotaThresholdSignal(
                        "quota-threshold.v1",
                        RiskIds.relationId(),
                        event.getTenantId(),
                        event.getWorkspaceId(),
                        event.getAppId(),
                        event.getEnvironment(),
                        reservation.metricCode(),
                        reservation.period(),
                        reservation.thresholdPercent(),
                        reservation.used(),
                        reservation.limit(),
                        acceptedAt.toInstant(ZoneOffset.UTC).toEpochMilli());
        OutboxEventEntity outbox = new OutboxEventEntity();
        outbox.setOutboxId(RiskIds.outboxId());
        outbox.setTenantId(event.getTenantId());
        outbox.setAppId(event.getAppId());
        outbox.setEnvironmentId(event.getEnvironment());
        outbox.setAggregateType("QUOTA_THRESHOLD");
        outbox.setAggregateId(
                String.join(
                        ":",
                        reservation.metricCode(),
                        reservation.period(),
                        String.valueOf(reservation.thresholdPercent())));
        outbox.setEventType("QUOTA_THRESHOLD_REACHED");
        outbox.setEventPayloadJson(json(signal));
        outbox.setEventKey(
                String.join(
                        "|",
                        event.getTenantId(),
                        reservation.metricCode(),
                        reservation.period(),
                        String.valueOf(reservation.thresholdPercent())));
        outbox.setTopicHint("risk.quota.signal.v1");
        outbox.setStatus("READY");
        outbox.setSendCount(0);
        outbox.setMaxSendCount(10);
        outbox.setNextSendAt(acceptedAt);
        outbox.setCreatedAt(acceptedAt);
        outbox.setUpdatedAt(acceptedAt);
        outbox.setCreatedBy("event-quota");
        outbox.setUpdatedBy("event-quota");
        outbox.setRowVersion(1L);
        outbox.setRequestId(event.getRequestId());
        outbox.setTraceId(event.getTraceId());
        outboxMapper.insert(outbox);
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("outbox payload cannot be serialized", failure);
        }
    }

    private String eventJson(EventEnvelope event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException failure) {
            throw new IllegalArgumentException("event envelope is not serializable", failure);
        }
    }

    private EventIngestEntity findByTenantEvent(String tenantId, String eventId) {
        return mapper.selectOne(
                new LambdaQueryWrapper<EventIngestEntity>()
                        .eq(EventIngestEntity::getTenantId, tenantId)
                        .eq(EventIngestEntity::getEventId, eventId)
                        .last("LIMIT 1"));
    }

    private void assertSameScope(EventIngestEntity existing, EventEnvelope incoming) {
        if (!existing.getWorkspaceId().equals(incoming.getWorkspaceId())
                || !existing.getAppId().equals(incoming.getAppId())
                || !existing.getEnvironmentId().equals(incoming.getEnvironment())) {
            throw new EventIngestConflictException(
                    "eventId already exists in another application scope");
        }
    }

    private EventIngestReceipt receipt(
            EventIngestEntity entity,
            List<EventValidationError> errors,
            boolean duplicate,
            boolean replayed) {
        String status = entity.getValidationStatus();
        return new EventIngestReceipt(
                entity.getEventId(),
                entity.getTenantId(),
                entity.getWorkspaceId(),
                entity.getAppId(),
                entity.getEnvironmentId(),
                entity.getEventType(),
                entity.getSchemaVersion(),
                status,
                errors,
                duplicate,
                replayed,
                List.of("INVALID", "REJECTED").contains(status),
                epochMillis(entity.getReceivedAt()));
    }

    private List<EventValidationError> errors(EventIngestEntity entity) {
        if (blank(entity.getValidationErrorsJson())) return List.of();
        try {
            return objectMapper.readValue(entity.getValidationErrorsJson(), ERRORS);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("event validation errors are corrupted", failure);
        }
    }

    private String errorsJson(List<EventValidationError> errors) {
        if (errors == null || errors.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(errors);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException(
                    "event validation errors cannot be serialized", failure);
        }
    }

    private byte[] payload(EventEnvelope event) {
        try {
            return objectMapper.writeValueAsBytes(event.getPayload());
        } catch (JsonProcessingException failure) {
            throw new IllegalArgumentException("event payload is not serializable", failure);
        }
    }

    private static LocalDateTime eventTime(EventEnvelope event, LocalDateTime fallback) {
        return event.getOccurredAt() > 0
                ? LocalDateTime.ofInstant(
                        Instant.ofEpochMilli(event.getOccurredAt()), ZoneOffset.UTC)
                : fallback;
    }

    private static String schemaCode(EventEnvelope event) {
        return blank(event.getEventType())
                ? "riskflow.event.unknown"
                : "riskflow.event." + event.getEventType().toLowerCase(Locale.ROOT);
    }

    private static String subjectHash(EventEnvelope event) {
        String subject =
                blank(event.getSubjectId())
                        ? "missing:" + event.getEventId()
                        : event.getSubjectId();
        return sha256(subject.getBytes(StandardCharsets.UTF_8));
    }

    private static String dedupeKey(EventEnvelope event) {
        String value =
                String.join(
                        "|",
                        safe(event.getTenantId()),
                        safe(event.getAppId()),
                        safe(event.getEnvironment()),
                        safe(event.getEventId()),
                        safe(event.getEventType()));
        return sha256(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256(byte[] value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static long epochMillis(LocalDateTime value) {
        return value == null ? 0L : value.toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    private record PreparedEvent(
            EventEnvelope event,
            String sourceSystem,
            String status,
            List<EventValidationError> errors,
            byte[] payloadBytes,
            String payloadHash) {}
}
