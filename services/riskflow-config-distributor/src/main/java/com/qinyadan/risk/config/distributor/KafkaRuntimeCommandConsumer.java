package com.qinyadan.risk.config.distributor;

import com.qinyadan.risk.contracts.release.RuntimeAck;
import com.qinyadan.risk.contracts.release.RuntimeCommand;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;

/** Official Kafka Consumer SDK adapter. It commits only after handler and ACK succeed. */
@Slf4j
public class KafkaRuntimeCommandConsumer implements AutoCloseable {
    private final RuntimeCommandConsumerProperties properties;
    private final RuntimeCommandHandler handler;
    private final RuntimeAckPublisher ackPublisher;
    private final AtomicBoolean running = new AtomicBoolean();
    private KafkaConsumer<String, String> consumer;

    public KafkaRuntimeCommandConsumer(
            RuntimeCommandConsumerProperties properties,
            RuntimeCommandHandler handler,
            RuntimeAckPublisher ackPublisher) {
        this.properties = properties;
        this.handler = handler;
        this.ackPublisher = ackPublisher;
    }

    public void run() {
        if (!properties.isEnabled()) {
            log.info("Runtime command consumer is disabled");
            return;
        }
        consumer = new KafkaConsumer<>(consumerProperties());
        consumer.subscribe(List.of(properties.getTopic()));
        running.set(true);
        try {
            while (running.get()) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofSeconds(1));
                for (ConsumerRecord<String, String> record : records) process(record);
                if (!records.isEmpty()) consumer.commitSync();
            }
        } finally {
            consumer.close();
            consumer = null;
        }
    }

    private void process(ConsumerRecord<String, String> record) {
        org.apache.kafka.common.header.Header eventHeader =
                record.headers().lastHeader("event-type");
        String eventType =
                eventHeader == null
                        ? record.key()
                        : new String(eventHeader.value(), java.nio.charset.StandardCharsets.UTF_8);
        RuntimeCommand command = new RuntimeCommand(record.key(), eventType, record.value());
        try {
            RuntimeAck ack = handler.handle(command);
            ackPublisher.publish(ack);
        } catch (Exception failure) {
            RuntimeAck failed =
                    new RuntimeAck(
                            null,
                            null,
                            null,
                            null,
                            null,
                            properties.getRuntimeType(),
                            properties.getInstanceId(),
                            "PREPARE",
                            "FAILED",
                            null,
                            failure.getMessage());
            try {
                ackPublisher.publish(failed);
            } catch (Exception ackFailure) {
                log.error(
                        "Failed to publish runtime failure ACK for Kafka offset {}",
                        record.offset(),
                        ackFailure);
            }
            throw new IllegalStateException("runtime command processing failed", failure);
        }
    }

    private Properties consumerProperties() {
        Properties value = new Properties();
        value.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, properties.getBootstrapServers());
        value.put(ConsumerConfig.GROUP_ID_CONFIG, properties.getGroupId());
        value.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        value.put(
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        value.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");
        value.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, properties.getMaxPollRecords());
        value.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
        return value;
    }

    public void stop() {
        running.set(false);
        if (consumer != null) consumer.wakeup();
    }

    @Override
    public void close() {
        stop();
    }
}
