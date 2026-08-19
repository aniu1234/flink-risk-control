package com.qinyadan.risk.config.distributor;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class RuntimeCommandConsumerProperties {
    private String bootstrapServers;
    private String groupId = "riskflow-config-distributor";
    private String topic = "riskflow.config.commands";
    private String instanceId;
    private String runtimeType = "CONFIG_DISTRIBUTOR";
    private int maxPollRecords = 100;
    private boolean enabled;
}
