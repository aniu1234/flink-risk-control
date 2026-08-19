package com.qinyadan.risk.streaming.sink;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.RiskResult;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.apache.flink.api.common.serialization.SerializationSchema;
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
}
