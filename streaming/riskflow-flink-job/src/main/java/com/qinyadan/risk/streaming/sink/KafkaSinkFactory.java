package com.qinyadan.risk.streaming.sink;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.contracts.decision.RiskResult;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.streaming.key.TenantSubjectKey;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.apache.flink.api.common.serialization.SerializationSchema;
import org.apache.flink.connector.base.DeliveryGuarantee;
import org.apache.flink.connector.kafka.sink.KafkaRecordSerializationSchema;
import org.apache.flink.connector.kafka.sink.KafkaSink;
import org.apache.kafka.clients.producer.ProducerConfig;

/**
 * Kafka Sink 工厂 将 RiskResult 序列化为 JSON 后发送到 Kafka topic
 *
 * <p>下游消费者（如 Web 后端、告警系统、数据仓库）可订阅此 topic 获取实时风险结果
 */
public class KafkaSinkFactory {

    private static final String RISK_RESULT_TOPIC = "risk-results";
    private static final ObjectMapper objectMapper = new ObjectMapper();

    public static KafkaSink<DecisionFact> createDecisionFactSink(
            String bootstrapServers,
            String topic,
            String transactionalIdPrefix,
            int transactionTimeoutMs) {
        return KafkaSink.<DecisionFact>builder()
                .setBootstrapServers(bootstrapServers)
                .setDeliveryGuarantee(DeliveryGuarantee.EXACTLY_ONCE)
                .setTransactionalIdPrefix(transactionalIdPrefix)
                .setKafkaProducerConfig(transactionProperties(transactionTimeoutMs))
                .setRecordSerializer(
                        KafkaRecordSerializationSchema.<DecisionFact>builder()
                                .setTopic(topic)
                                .setKeySerializationSchema(
                                        fact ->
                                                String.join(
                                                                "|",
                                                                fact.getTenantId(),
                                                                fact.getWorkspaceId(),
                                                                fact.getAppId(),
                                                                fact.getEnvironment(),
                                                                TenantSubjectKey.sha256(
                                                                        fact.getSubjectId()))
                                                        .getBytes(StandardCharsets.UTF_8))
                                .setValueSerializationSchema(new JsonSerializationSchema<>())
                                .build())
                .build();
    }

    public static KafkaSink<EventEnvelope> createEventEnvelopeSink(
            String bootstrapServers,
            String topic,
            String transactionalIdPrefix,
            int transactionTimeoutMs) {
        return KafkaSink.<EventEnvelope>builder()
                .setBootstrapServers(bootstrapServers)
                .setDeliveryGuarantee(DeliveryGuarantee.EXACTLY_ONCE)
                .setTransactionalIdPrefix(transactionalIdPrefix)
                .setKafkaProducerConfig(transactionProperties(transactionTimeoutMs))
                .setRecordSerializer(
                        KafkaRecordSerializationSchema.<EventEnvelope>builder()
                                .setTopic(topic)
                                .setKeySerializationSchema(
                                        event ->
                                                String.join(
                                                                "|",
                                                                event.getTenantId(),
                                                                event.getWorkspaceId(),
                                                                event.getAppId(),
                                                                event.getEnvironment(),
                                                                TenantSubjectKey.sha256(
                                                                        event.getSubjectId()))
                                                        .getBytes(StandardCharsets.UTF_8))
                                .setValueSerializationSchema(new JsonSerializationSchema<>())
                                .build())
                .build();
    }

    private static Properties transactionProperties(int transactionTimeoutMs) {
        if (transactionTimeoutMs <= 0) {
            throw new IllegalArgumentException("transactionTimeoutMs must be positive");
        }
        Properties properties = new Properties();
        properties.put(
                ProducerConfig.TRANSACTION_TIMEOUT_CONFIG, Integer.toString(transactionTimeoutMs));
        return properties;
    }

    /**
     * 创建风险结果 KafkaSink
     *
     * @param bootstrapServers Kafka 集群地址
     * @return KafkaSink<RiskResult>
     */
    public static KafkaSink<RiskResult> createRiskResultSink(String bootstrapServers) {
        Properties producerProps = new Properties();
        producerProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        producerProps.put(ProducerConfig.ACKS_CONFIG, "all");
        producerProps.put(ProducerConfig.RETRIES_CONFIG, "3");
        producerProps.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, "true");
        producerProps.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "lz4");
        producerProps.put(ProducerConfig.BATCH_SIZE_CONFIG, "16384");
        producerProps.put(ProducerConfig.LINGER_MS_CONFIG, "5");

        return KafkaSink.<RiskResult>builder()
                .setBootstrapServers(bootstrapServers)
                .setRecordSerializer(
                        KafkaRecordSerializationSchema.<RiskResult>builder()
                                .setTopic(RISK_RESULT_TOPIC)
                                .setKeySerializationSchema(
                                        (SerializationSchema<RiskResult>)
                                                value ->
                                                        (value.getUserId() != null
                                                                        ? value.getUserId()
                                                                        : "")
                                                                .getBytes(StandardCharsets.UTF_8))
                                .setValueSerializationSchema(new RiskResultSerializationSchema())
                                .build())
                .setKafkaProducerConfig(producerProps)
                .build();
    }

    /** RiskResult JSON 序列化（Flink SerializationSchema） */
    public static class RiskResultSerializationSchema implements SerializationSchema<RiskResult> {
        private final ObjectMapper mapper = new ObjectMapper();

        @Override
        public byte[] serialize(RiskResult element) {
            try {
                return mapper.writeValueAsBytes(element);
            } catch (Exception e) {
                throw new RuntimeException("Failed to serialize RiskResult", e);
            }
        }

        @Override
        public void open(InitializationContext context) throws Exception {
            // no-op
        }
    }

    private static final class JsonSerializationSchema<T> implements SerializationSchema<T> {
        private static final long serialVersionUID = 1L;
        private transient ObjectMapper mapper;

        @Override
        public byte[] serialize(T element) {
            try {
                if (mapper == null) mapper = new ObjectMapper();
                return mapper.writeValueAsBytes(element);
            } catch (Exception failure) {
                throw new IllegalStateException("Failed to serialize Kafka value", failure);
            }
        }
    }
}
