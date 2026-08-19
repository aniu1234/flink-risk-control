package com.qinyadan.risk.online.runtime;

import com.qinyadan.risk.config.distributor.KafkaRuntimeCommandConsumer;
import com.qinyadan.risk.config.distributor.RuntimeAckPublisher;
import com.qinyadan.risk.config.distributor.RuntimeCommandConsumerProperties;
import com.qinyadan.risk.config.distributor.RuntimeCommandHandler;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "riskflow.runtime-consumer.enabled", havingValue = "true")
public class OnlineRuntimeCommandAdapter {
    private final KafkaRuntimeCommandConsumer consumer;
    private Thread consumerThread;

    public OnlineRuntimeCommandAdapter(
            RuntimeSnapshotCommandHandler handler,
            HttpRuntimeAckPublisher ackPublisher,
            @Value("${riskflow.runtime-consumer.bootstrap-servers:localhost:9092}")
                    String bootstrapServers,
            @Value("${riskflow.runtime-consumer.group-id:riskflow-online}") String groupId,
            @Value("${riskflow.runtime-consumer.topic:riskflow.config.commands}") String topic,
            @Value("${riskflow.runtime-consumer.instance-id:online-local}") String instanceId) {
        RuntimeCommandConsumerProperties properties = new RuntimeCommandConsumerProperties();
        properties.setEnabled(true);
        properties.setBootstrapServers(bootstrapServers);
        properties.setGroupId(groupId);
        properties.setTopic(topic);
        properties.setInstanceId(instanceId);
        properties.setRuntimeType("ONLINE");
        RuntimeCommandHandler commandHandler = handler;
        RuntimeAckPublisher runtimeAckPublisher = ackPublisher;
        this.consumer =
                new KafkaRuntimeCommandConsumer(properties, commandHandler, runtimeAckPublisher);
    }

    @PostConstruct
    public void start() {
        consumerThread = new Thread(consumer::run, "riskflow-online-command-consumer");
        consumerThread.setDaemon(true);
        consumerThread.start();
    }

    @PreDestroy
    public void stop() {
        consumer.stop();
        if (consumerThread != null) consumerThread.interrupt();
    }
}
