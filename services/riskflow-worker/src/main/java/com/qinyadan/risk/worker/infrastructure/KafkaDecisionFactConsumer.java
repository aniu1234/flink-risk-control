package com.qinyadan.risk.worker.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.platform.retry.BoundedRetryExecutor;
import com.qinyadan.risk.worker.application.DecisionFactPersistenceService;
import com.qinyadan.risk.worker.application.DecisionFactPersistenceService.RecordMetadata;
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
@ConditionalOnProperty(name = "riskflow.worker.decision-fact.enabled", havingValue = "true")
public class KafkaDecisionFactConsumer {
    private final DecisionFactPersistenceService persistenceService;
    private final ObjectMapper objectMapper;
    private final String bootstrapServers;
    private final String topic;
    private final String dlqTopic;
    private final String groupId;
    private final BoundedRetryExecutor retry;
    private KafkaConsumer<String, String> consumer;
    private KafkaProducer<String, String> dlqProducer;

    public KafkaDecisionFactConsumer(
            DecisionFactPersistenceService persistenceService,
            ObjectMapper objectMapper,
            @Value("${riskflow.worker.kafka.bootstrap-servers:localhost:9092}")
                    String bootstrapServers,
            @Value("${riskflow.worker.decision-fact.topic:risk.decision.fact.v1}") String topic,
            @Value("${riskflow.worker.decision-fact.dlq-topic:risk.decision.fact.dlq.v1}")
                    String dlqTopic,
            @Value("${riskflow.worker.decision-fact.group-id:riskflow-fact-writer-v1}")
                    String groupId,
            @Value("${riskflow.worker.decision-fact.max-attempts:3}") int maxAttempts) {
        this.persistenceService = persistenceService;
        this.objectMapper = objectMapper;
        this.bootstrapServers = bootstrapServers;
        this.topic = topic;
        this.dlqTopic = dlqTopic;
        this.groupId = groupId;
        this.retry = new BoundedRetryExecutor(maxAttempts);
    }

    @PostConstruct
    void start() {
        Properties consumerProps = new Properties();
        consumerProps.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        consumerProps.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        consumerProps.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 100);
        consumerProps.put(ConsumerConfig.ISOLATION_LEVEL_CONFIG, "read_committed");
        consumer = new KafkaConsumer<>(consumerProps);
        consumer.subscribe(List.of(topic));
        Properties producerProps = new Properties();
        producerProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        producerProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        producerProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        producerProps.put(ProducerConfig.ACKS_CONFIG, "all");
        producerProps.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        producerProps.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 10_000);
        producerProps.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 5_000);
        dlqProducer = new KafkaProducer<>(producerProps);
    }

    @Scheduled(fixedDelayString = "${riskflow.worker.decision-fact.poll-delay-ms:500}")
    public synchronized void poll() {
        ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(250));
        for (ConsumerRecord<String, String> record : records) process(record);
        if (!records.isEmpty()) consumer.commitSync(Duration.ofSeconds(5));
    }

    private void process(ConsumerRecord<String, String> record) {
        try {
            retry.execute(
                    () -> {
                        DecisionFact fact =
                                objectMapper.readValue(record.value(), DecisionFact.class);
                        persistenceService.persist(
                                fact,
                                new RecordMetadata(
                                        record.topic(),
                                        record.partition(),
                                        record.offset(),
                                        record.key() == null ? fact.getDecisionId() : record.key(),
                                        groupId));
                        return null;
                    });
        } catch (Exception failure) {
            try {
                ProducerRecord<String, String> dlq =
                        new ProducerRecord<>(dlqTopic, record.key(), record.value());
                dlq.headers().add("source-topic", record.topic().getBytes(StandardCharsets.UTF_8));
                dlq.headers()
                        .add(
                                "failure-type",
                                failure.getClass()
                                        .getSimpleName()
                                        .getBytes(StandardCharsets.UTF_8));
                dlqProducer.send(dlq).get(5, TimeUnit.SECONDS);
                log.error(
                        "Decision fact moved to DLQ topic={} partition={} offset={}",
                        record.topic(),
                        record.partition(),
                        record.offset());
            } catch (Exception dlqFailure) {
                consumer.seek(
                        new org.apache.kafka.common.TopicPartition(
                                record.topic(), record.partition()),
                        record.offset());
                throw new IllegalStateException("decision fact DLQ publish failed", dlqFailure);
            }
        }
    }

    @PreDestroy
    void stop() {
        if (consumer != null) consumer.close(Duration.ofSeconds(5));
        if (dlqProducer != null) dlqProducer.close(Duration.ofSeconds(5));
    }
}
