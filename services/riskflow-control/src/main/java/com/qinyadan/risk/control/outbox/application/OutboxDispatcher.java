package com.qinyadan.risk.control.outbox.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.qinyadan.risk.control.outbox.infrastructure.KafkaEventPublisher;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventEntity;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventMapper;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "riskflow.outbox.dispatcher.enabled", havingValue = "true")
public class OutboxDispatcher {
    private final OutboxEventMapper mapper;
    private final KafkaEventPublisher publisher;
    private final int batchSize;
    private final long processingTimeoutSeconds;

    public OutboxDispatcher(
            OutboxEventMapper mapper,
            KafkaEventPublisher publisher,
            @Value("${riskflow.outbox.dispatcher.batch-size:100}") int batchSize,
            @Value("${riskflow.outbox.dispatcher.processing-timeout-seconds:300}")
                    long processingTimeoutSeconds) {
        this.mapper = mapper;
        this.publisher = publisher;
        this.batchSize = Math.max(1, Math.min(batchSize, 1000));
        this.processingTimeoutSeconds = Math.max(30, processingTimeoutSeconds);
    }

    @Scheduled(fixedDelayString = "${riskflow.outbox.dispatcher.fixed-delay-ms:1000}")
    public void dispatch() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        List<OutboxEventEntity> candidates =
                new ArrayList<>(
                        mapper.selectList(
                                new LambdaQueryWrapper<OutboxEventEntity>()
                                        .in(OutboxEventEntity::getStatus, "READY", "FAILED")
                                        .le(OutboxEventEntity::getNextSendAt, now)
                                        .orderByAsc(OutboxEventEntity::getCreatedAt)
                                        .last("LIMIT " + batchSize)));
        if (candidates.size() < batchSize) {
            candidates.addAll(
                    mapper.selectList(
                            new LambdaQueryWrapper<OutboxEventEntity>()
                                    .eq(OutboxEventEntity::getStatus, "PROCESSING")
                                    .le(
                                            OutboxEventEntity::getUpdatedAt,
                                            now.minusSeconds(processingTimeoutSeconds))
                                    .orderByAsc(OutboxEventEntity::getUpdatedAt)
                                    .last("LIMIT " + (batchSize - candidates.size()))));
        }
        for (OutboxEventEntity event : candidates) dispatch(event, now);
    }

    private void dispatch(OutboxEventEntity event, LocalDateTime now) {
        int sendCount = value(event.getSendCount(), 0) + 1;
        long rowVersion = value(event.getRowVersion(), 1L);
        int claimed =
                mapper.update(
                        null,
                        new LambdaUpdateWrapper<OutboxEventEntity>()
                                .eq(OutboxEventEntity::getOutboxId, event.getOutboxId())
                                .eq(OutboxEventEntity::getTenantId, event.getTenantId())
                                .eq(OutboxEventEntity::getStatus, event.getStatus())
                                .eq(OutboxEventEntity::getRowVersion, rowVersion)
                                .set(OutboxEventEntity::getStatus, "PROCESSING")
                                .set(OutboxEventEntity::getSendCount, sendCount)
                                .set(OutboxEventEntity::getUpdatedAt, now)
                                .set(OutboxEventEntity::getUpdatedBy, "outbox-dispatcher")
                                .set(OutboxEventEntity::getRowVersion, rowVersion + 1));
        if (claimed != 1) return;
        event.setSendCount(sendCount);
        event.setRowVersion(rowVersion + 1);
        publisher
                .publish(
                        event.getTopicHint(),
                        event.getEventType(),
                        event.getEventKey(),
                        event.getEventPayloadJson())
                .whenComplete(
                        (metadata, failure) -> {
                            if (failure == null) markSent(event);
                            else markFailed(event, failure);
                        });
    }

    private void markSent(OutboxEventEntity event) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        mapper.update(
                null,
                new LambdaUpdateWrapper<OutboxEventEntity>()
                        .eq(OutboxEventEntity::getOutboxId, event.getOutboxId())
                        .eq(OutboxEventEntity::getTenantId, event.getTenantId())
                        .eq(OutboxEventEntity::getStatus, "PROCESSING")
                        .eq(OutboxEventEntity::getRowVersion, event.getRowVersion())
                        .set(OutboxEventEntity::getStatus, "SENT")
                        .set(OutboxEventEntity::getNextSendAt, null)
                        .set(OutboxEventEntity::getLastError, null)
                        .set(OutboxEventEntity::getUpdatedAt, now)
                        .set(OutboxEventEntity::getUpdatedBy, "outbox-dispatcher")
                        .set(OutboxEventEntity::getRowVersion, event.getRowVersion() + 1));
    }

    private void markFailed(OutboxEventEntity event, Throwable failure) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        int maxSendCount = Math.max(1, value(event.getMaxSendCount(), 10));
        boolean exhausted = event.getSendCount() >= maxSendCount;
        long backoffSeconds = Math.min(300L, 1L << Math.min(event.getSendCount(), 8));
        mapper.update(
                null,
                new LambdaUpdateWrapper<OutboxEventEntity>()
                        .eq(OutboxEventEntity::getOutboxId, event.getOutboxId())
                        .eq(OutboxEventEntity::getTenantId, event.getTenantId())
                        .eq(OutboxEventEntity::getStatus, "PROCESSING")
                        .eq(OutboxEventEntity::getRowVersion, event.getRowVersion())
                        .set(OutboxEventEntity::getStatus, exhausted ? "DEAD_LETTER" : "FAILED")
                        .set(
                                OutboxEventEntity::getNextSendAt,
                                exhausted ? null : now.plusSeconds(backoffSeconds))
                        .set(OutboxEventEntity::getLastError, message(failure))
                        .set(OutboxEventEntity::getUpdatedAt, now)
                        .set(OutboxEventEntity::getUpdatedBy, "outbox-dispatcher")
                        .set(OutboxEventEntity::getRowVersion, event.getRowVersion() + 1));
    }

    private static String message(Throwable failure) {
        Throwable value = failure.getCause() == null ? failure : failure.getCause();
        String message = value.getMessage();
        if (message == null || message.isBlank()) message = value.getClass().getSimpleName();
        return message.substring(0, Math.min(message.length(), 255));
    }

    private static int value(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    private static long value(Long value, long fallback) {
        return value == null ? fallback : value;
    }
}
