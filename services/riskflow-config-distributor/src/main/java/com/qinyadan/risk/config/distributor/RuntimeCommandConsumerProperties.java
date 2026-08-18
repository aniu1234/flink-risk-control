package com.qinyadan.risk.config.distributor;

import lombok.Data;

@Data
public class RuntimeCommandConsumerProperties {
    private String bootstrapServers;
    private String groupId = "riskflow-config-distributor";
    private String topic = "riskflow.config.commands";
    private String instanceId;
    private String runtimeType = "CONFIG_DISTRIBUTOR";
    private int maxPollRecords = 100;
    private boolean enabled;
}
