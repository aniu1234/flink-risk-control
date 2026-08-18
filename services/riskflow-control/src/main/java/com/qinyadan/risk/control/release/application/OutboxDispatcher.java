package com.qinyadan.risk.control.release.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.release.infrastructure.ConfigReleaseMapper;
import com.qinyadan.risk.control.release.infrastructure.KafkaCommandPublisher;
import com.qinyadan.risk.control.release.infrastructure.OutboxEventEntity;
import com.qinyadan.risk.control.release.infrastructure.OutboxEventMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(name = "riskflow.outbox.dispatcher.enabled", havingValue = "true")
public class OutboxDispatcher {
    private final OutboxEventMapper outboxEventMapper;
    private final KafkaCommandPublisher publisher;
    private final int batchSize;
    private final ConcurrentHashMap<String, Boolean> inFlight = new ConcurrentHashMap<>();

    public OutboxDispatcher(OutboxEventMapper outboxEventMapper,
                            KafkaCommandPublisher publisher,
                            @Value("${riskflow.outbox.dispatcher.batch-size:100}") int batchSize) {
        this.outboxEventMapper = outboxEventMapper;
        this.publisher = publisher;
        this.batchSize = Math.max(1, Math.min(batchSize, 1000));
    }

    @Scheduled(fixedDelayString = "${riskflow.outbox.dispatcher.fixed-delay-ms:1000}")
    public void dispatch() {
        List<OutboxEventEntity> events = outboxEventMapper.selectList(new LambdaQueryWrapper<OutboxEventEntity>()
                .in(OutboxEventEntity::getStatus, "PENDING", "RETRYING")
                .le(OutboxEventEntity::getAvailableAt, LocalDateTime.now())
                .orderByAsc(OutboxEventEntity::getCreatedAt)
                .last("LIMIT " + batchSize));
        for (OutboxEventEntity event : events) {
            if (inFlight.putIfAbsent(event.getOutboxId(), Boolean.TRUE) != null) continue;
            publisher.publish(event.getEventType(), event.getEventKey(), event.getPayloadJson())
                    .whenComplete((metadata, failure) -> {
                        try {
                            if (failure == null) markSent(event);
                            else markRetry(event, failure);
                        } finally {
                            inFlight.remove(event.getOutboxId());
                        }
                    });
        }
    }

    private void markSent(OutboxEventEntity event) {
        LocalDateTime now = LocalDateTime.now();
        event.setStatus("SENT");
        event.setPublishedAt(now);
        event.setUpdatedAt(now);
        event.setUpdatedBy("outbox-dispatcher");
        event.setRowVersion(event.getRowVersion() == null ? 1L : event.getRowVersion() + 1L);
        outboxEventMapper.updateById(event);
    }

    private void markRetry(OutboxEventEntity event, Throwable failure) {
        LocalDateTime now = LocalDateTime.now();
        int retryCount = event.getRetryCount() == null ? 0 : event.getRetryCount() + 1;
        long backoffSeconds = Math.min(300L, 1L << Math.min(retryCount, 8));
        event.setStatus(retryCount >= 12 ? "FAILED" : "RETRYING");
        event.setRetryCount(retryCount);
        event.setLastError(message(failure));
        event.setAvailableAt(now.plusSeconds(backoffSeconds));
        event.setUpdatedAt(now);
        event.setUpdatedBy("outbox-dispatcher");
        event.setRowVersion(event.getRowVersion() == null ? 1L : event.getRowVersion() + 1L);
        outboxEventMapper.updateById(event);
    }

    private static String message(Throwable failure) {
        String value = failure.getMessage();
        return value == null ? failure.getClass().getSimpleName() : value.substring(0, Math.min(value.length(), 500));
    }
}
