package com.qinyadan.risk.control.outbox.infrastructure;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.producer.Callback;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class KafkaEventPublisher {
    private final boolean enabled;
    private final String bootstrapServers;
    private final String defaultTopic;
    private KafkaProducer<String, String> producer;

    public KafkaEventPublisher(
            @Value("${riskflow.outbox.dispatcher.enabled:false}") boolean enabled,
            @Value("${riskflow.outbox.kafka.bootstrap-servers:localhost:9092}")
                    String bootstrapServers,
            @Value("${riskflow.outbox.kafka.command-topic:riskflow.config.commands}")
                    String defaultTopic) {
        this.enabled = enabled;
        this.bootstrapServers = bootstrapServers;
        this.defaultTopic = defaultTopic;
    }

    @PostConstruct
    public void start() {
        if (!enabled) return;
        Properties properties = new Properties();
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        properties.put(
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        properties.put(
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        properties.put(ProducerConfig.ACKS_CONFIG, "all");
        properties.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, "true");
        properties.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, "5");
        properties.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, "120000");
        producer = new KafkaProducer<>(properties);
    }

    public CompletableFuture<RecordMetadata> publish(
            String topicHint, String eventType, String eventKey, String payload) {
        if (!enabled || producer == null) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Kafka dispatcher is disabled"));
        }
        String topic = topicHint == null || topicHint.isBlank() ? defaultTopic : topicHint;
        if (!topic.matches("[a-zA-Z0-9._-]{1,128}")) {
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException("Kafka topic is invalid"));
        }
        CompletableFuture<RecordMetadata> result = new CompletableFuture<>();
        Callback callback =
                (metadata, exception) -> {
                    if (exception != null) result.completeExceptionally(exception);
                    else result.complete(metadata);
                };
        ProducerRecord<String, String> record = new ProducerRecord<>(topic, eventKey, payload);
        record.headers().add("event-type", eventType.getBytes(StandardCharsets.UTF_8));
        producer.send(record, callback);
        return result;
    }

    @PreDestroy
    public void stop() {
        if (producer != null) producer.close();
    }
}
