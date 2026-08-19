package com.qinyadan.risk.control.eventing.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.contracts.event.EventIngestCommand;
import com.qinyadan.risk.control.eventing.infrastructure.EventIngestEntity;
import com.qinyadan.risk.control.eventing.infrastructure.EventIngestMapper;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventEntity;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventMapper;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EventIngestApplicationServiceTest {
    @BeforeAll
    static void initializeTableMetadata() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                EventIngestEntity.class);
    }

    private final EventIngestMapper mapper = mock(EventIngestMapper.class);
    private final OutboxEventMapper outboxMapper = mock(OutboxEventMapper.class);
    private final EventQuotaGate quotaGate = EventQuotaGate.noop();
    private final UsageLedgerWriter usageLedgerWriter = mock(UsageLedgerWriter.class);
    private final EventIngestApplicationService service =
            new EventIngestApplicationService(
                    mapper, outboxMapper, new ObjectMapper(), quotaGate, usageLedgerWriter);

    @Test
    void storesAValidEventWithoutPersistingTheRawSubject() {
        var receipt = service.record(new EventIngestCommand(login("evt_1"), "API"));

        assertEquals("OK", receipt.validationStatus());
        assertFalse(receipt.replayable());
        verify(mapper).insert(any(EventIngestEntity.class));
        verify(outboxMapper).insert(any(OutboxEventEntity.class));
        verify(usageLedgerWriter)
                .appendAcceptedEvent(any(EventEnvelope.class), any(LocalDateTime.class));
    }

    @Test
    void storesSchemaErrorsForLaterQueryAndReplay() {
        EventEnvelope order =
                envelope("evt_2", "ORDER", Map.of("orderId", "order_1", "amount", -1));

        var receipt = service.record(new EventIngestCommand(order, "API"));

        assertEquals("INVALID", receipt.validationStatus());
        assertEquals("ORDER_AMOUNT_INVALID", receipt.validationErrors().get(0).code());
        assertTrue(receipt.replayable());
        verify(outboxMapper, never()).insert(any(OutboxEventEntity.class));
        verify(usageLedgerWriter, never()).appendAcceptedEvent(any(), any());
    }

    @Test
    void marksAnAcceptedDuplicateWithoutInsertingItAgain() {
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existing("OK"));

        var receipt = service.record(new EventIngestCommand(login("evt_1"), "API"));

        assertEquals("DUPLICATE", receipt.validationStatus());
        assertTrue(receipt.duplicate());
        verify(mapper, never()).insert(any(EventIngestEntity.class));
        verify(mapper).update(isNull(), any(LambdaUpdateWrapper.class));
        verify(outboxMapper, never()).insert(any(OutboxEventEntity.class));
    }

    @Test
    void revalidatesAnInvalidEventWithCorrectedPayload() {
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existing("INVALID"));

        var receipt =
                service.replay(new EventIngestCommand(login("evt_1"), "REPLAY")).orElseThrow();

        assertEquals("OK", receipt.validationStatus());
        assertTrue(receipt.replayed());
        verify(mapper).update(isNull(), any(LambdaUpdateWrapper.class));
        verify(outboxMapper).insert(any(OutboxEventEntity.class));
    }

    private EventEnvelope login(String eventId) {
        return envelope(eventId, "LOGIN", Map.of("success", true));
    }

    private EventEnvelope envelope(String eventId, String eventType, Map<String, Object> payload) {
        return new EventEnvelope(
                eventId,
                "tenant-a",
                "workspace-a",
                "app-a",
                "environment-a",
                "subject-a",
                eventType,
                "v1",
                System.currentTimeMillis(),
                payload);
    }

    private EventIngestEntity existing(String status) {
        EventIngestEntity entity = new EventIngestEntity();
        entity.setEventId("evt_1");
        entity.setTenantId("tenant-a");
        entity.setWorkspaceId("workspace-a");
        entity.setAppId("app-a");
        entity.setEnvironmentId("environment-a");
        entity.setEventType("LOGIN");
        entity.setSchemaVersion("v1");
        entity.setValidationStatus(status);
        entity.setReceivedAt(LocalDateTime.now(ZoneOffset.UTC));
        return entity;
    }
}
