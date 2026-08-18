package com.qinyadan.risk.control.release.infrastructure;

import org.apache.kafka.clients.producer.Callback;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;

/** Kafka SDK adapter. Business and outbox code only depend on this boundary. */
@Component
public class KafkaCommandPublisher {
    private final boolean enabled;
    private final String bootstrapServers;
    private final String topic;
    private KafkaProducer<String, String> producer;

    public KafkaCommandPublisher(
            @Value("${riskflow.outbox.dispatcher.enabled:false}") boolean enabled,
            @Value("${riskflow.outbox.kafka.bootstrap-servers:localhost:9092}") String bootstrapServers,
            @Value("${riskflow.outbox.kafka.command-topic:riskflow.config.commands}") String topic) {
        this.enabled = enabled;
        this.bootstrapServers = bootstrapServers;
        this.topic = topic;
    }

    @PostConstruct
    public void start() {
        if (!enabled) return;
        Properties properties = new Properties();
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        properties.put(ProducerConfig.ACKS_CONFIG, "all");
        properties.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, "true");
        properties.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, "5");
        properties.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, "120000");
        this.producer = new KafkaProducer<>(properties);
    }

    public CompletableFuture<RecordMetadata> publish(String eventType, String eventKey, String payload) {
        if (!enabled || producer == null) {
            return CompletableFuture.failedFuture(new IllegalStateException("Kafka dispatcher is disabled"));
        }
        CompletableFuture<RecordMetadata> result = new CompletableFuture<>();
        Callback callback = (metadata, exception) -> {
            if (exception != null) result.completeExceptionally(exception);
            else result.complete(metadata);
        };
        ProducerRecord<String, String> record = new ProducerRecord<>(topic, eventKey, payload);
        record.headers().add("event-type", eventType.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        producer.send(record, callback);
        return result;
    }

    @PreDestroy
    public void stop() {
        if (producer != null) producer.close();
    }
}
