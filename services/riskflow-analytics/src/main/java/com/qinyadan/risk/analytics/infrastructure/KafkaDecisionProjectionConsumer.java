package com.qinyadan.risk.analytics.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.platform.retry.BoundedRetryExecutor;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(name = "riskflow.analytics.projection.enabled", havingValue = "true")
public class KafkaDecisionProjectionConsumer {
    private final ClickHouseDecisionRepository repository;
    private final ObjectMapper mapper;
    private final String bootstrap;
    private final String topic;
    private final String dlqTopic;
    private final String groupId;
    private final BoundedRetryExecutor retry;
    private KafkaConsumer<String, String> consumer;
    private KafkaProducer<String, String> producer;

    public KafkaDecisionProjectionConsumer(
            ClickHouseDecisionRepository repository,
            ObjectMapper mapper,
            @Value("${riskflow.analytics.kafka.bootstrap-servers:localhost:9092}") String bootstrap,
            @Value("${riskflow.analytics.projection.topic:risk.decision.fact.v1}") String topic,
            @Value("${riskflow.analytics.projection.dlq-topic:risk.analytics.projection.dlq.v1}")
                    String dlqTopic,
            @Value("${riskflow.analytics.projection.group-id:riskflow-analytics-v1}")
                    String groupId,
            @Value("${riskflow.analytics.projection.max-attempts:3}") int maxAttempts) {
        this.repository = repository;
        this.mapper = mapper;
        this.bootstrap = bootstrap;
        this.topic = topic;
        this.dlqTopic = dlqTopic;
        this.groupId = groupId;
        this.retry = new BoundedRetryExecutor(maxAttempts);
    }

    @PostConstruct
    void start() {
        Properties c = new Properties();
        c.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap);
        c.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        c.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        c.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        c.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        c.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
        consumer = new KafkaConsumer<>(c);
        consumer.subscribe(List.of(topic));
        Properties p = new Properties();
        p.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap);
        p.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        p.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        p.put(ProducerConfig.ACKS_CONFIG, "all");
        p.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        producer = new KafkaProducer<>(p);
    }

    @Scheduled(fixedDelayString = "${riskflow.analytics.projection.poll-delay-ms:500}")
    public synchronized void poll() {
        ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(250));
        for (ConsumerRecord<String, String> record : records) process(record);
        if (!records.isEmpty()) consumer.commitSync(Duration.ofSeconds(5));
    }

    private void process(ConsumerRecord<String, String> record) {
        try {
            retry.execute(
                    () -> {
                        repository.project(mapper.readValue(record.value(), DecisionFact.class));
                        return null;
                    });
        } catch (Exception failure) {
            try {
                ProducerRecord<String, String> dlq =
                        new ProducerRecord<>(dlqTopic, record.key(), record.value());
                dlq.headers().add("source-topic", record.topic().getBytes(StandardCharsets.UTF_8));
                producer.send(dlq).get(5, TimeUnit.SECONDS);
                log.error(
                        "Analytics projection moved to DLQ topic={} partition={} offset={}",
                        record.topic(),
                        record.partition(),
                        record.offset());
            } catch (Exception dlqFailure) {
                consumer.seek(
                        new org.apache.kafka.common.TopicPartition(
                                record.topic(), record.partition()),
                        record.offset());
                throw new IllegalStateException("analytics DLQ publish failed", dlqFailure);
            }
        }
    }

    @PreDestroy
    void stop() {
        if (consumer != null) consumer.close(Duration.ofSeconds(5));
        if (producer != null) producer.close(Duration.ofSeconds(5));
    }
}
