package com.qinyadan.risk.streaming.kafka;

import com.qinyadan.risk.contracts.event.ActivityEvent;
import com.qinyadan.risk.contracts.event.Event;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.contracts.event.LoginEvent;
import com.qinyadan.risk.contracts.event.OrderEvent;
import com.qinyadan.risk.contracts.release.RuntimeCommand;
import org.apache.flink.connector.kafka.source.KafkaSource;
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer;
import org.apache.kafka.clients.consumer.OffsetResetStrategy;

/**
 * KafkaSource 工厂类 - Flink 2.x 新 API
 *
 * <p>使用方式: KafkaSource<LoginEvent> loginSource =
 * KafkaSourceFactory.createLoginSource("localhost:9092"); DataStream<LoginEvent> loginStream =
 * env.fromSource(loginSource, WatermarkStrategy.noWatermarks(), "login-source");
 */
public class KafkaSourceFactory {

    private static final String LOGIN_TOPIC = "login-events";
    private static final String ORDER_TOPIC = "order-events";
    private static final String ACTIVITY_TOPIC = "activity-events";
    private static final String GROUP_ID = "flink-risk-control-group";

    public static KafkaSource<EventEnvelope> createEnvelopeSource(
            String bootstrapServers, String topic, String groupId) {
        return KafkaSource.<EventEnvelope>builder()
                .setBootstrapServers(bootstrapServers)
                .setTopics(topic)
                .setGroupId(groupId)
                .setValueOnlyDeserializer(new EventEnvelopeDeserializer())
                .setStartingOffsets(
                        OffsetsInitializer.committedOffsets(OffsetResetStrategy.EARLIEST))
                .build();
    }

    public static KafkaSource<RuntimeCommand> createRuntimeCommandSource(
            String bootstrapServers, String topic, String groupId) {
        return KafkaSource.<RuntimeCommand>builder()
                .setBootstrapServers(bootstrapServers)
                .setTopics(topic)
                .setGroupId(groupId)
                .setDeserializer(new RuntimeCommandKafkaDeserializer())
                .setStartingOffsets(
                        OffsetsInitializer.committedOffsets(OffsetResetStrategy.EARLIEST))
                .build();
    }

    /** 创建登录事件 KafkaSource */
    public static KafkaSource<LoginEvent> createLoginSource(String bootstrapServers) {
        return KafkaSource.<LoginEvent>builder()
                .setBootstrapServers(bootstrapServers)
                .setTopics(LOGIN_TOPIC)
                .setGroupId(GROUP_ID)
                .setValueOnlyDeserializer(new LoginEventDeserializer())
                .setStartingOffsets(OffsetsInitializer.earliest())
                .build();
    }

    /** 创建订单事件 KafkaSource */
    public static KafkaSource<OrderEvent> createOrderSource(String bootstrapServers) {
        return KafkaSource.<OrderEvent>builder()
                .setBootstrapServers(bootstrapServers)
                .setTopics(ORDER_TOPIC)
                .setGroupId(GROUP_ID)
                .setValueOnlyDeserializer(new OrderEventDeserializer())
                .setStartingOffsets(OffsetsInitializer.earliest())
                .build();
    }

    /** 创建活动事件 KafkaSource */
    public static KafkaSource<ActivityEvent> createActivitySource(String bootstrapServers) {
        return KafkaSource.<ActivityEvent>builder()
                .setBootstrapServers(bootstrapServers)
                .setTopics(ACTIVITY_TOPIC)
                .setGroupId(GROUP_ID)
                .setValueOnlyDeserializer(new ActivityEventDeserializer())
                .setStartingOffsets(OffsetsInitializer.earliest())
                .build();
    }

    /** 创建所有事件类型的统一 KafkaSource（单 Topic 多事件类型） 返回 DataStream<Event> 基类 */
    public static KafkaSource<Event> createUnifiedSource(String bootstrapServers) {
        return KafkaSource.<Event>builder()
                .setBootstrapServers(bootstrapServers)
                .setTopics(LOGIN_TOPIC, ORDER_TOPIC, ACTIVITY_TOPIC)
                .setGroupId(GROUP_ID)
                .setValueOnlyDeserializer(new KafkaEventDeserializer())
                .setStartingOffsets(OffsetsInitializer.earliest())
                .build();
    }
}
