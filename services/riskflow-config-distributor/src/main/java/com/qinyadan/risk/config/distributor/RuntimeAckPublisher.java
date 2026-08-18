package com.qinyadan.risk.config.distributor;

import com.qinyadan.risk.contracts.release.RuntimeAck;

@FunctionalInterface
public interface RuntimeAckPublisher {
    void publish(RuntimeAck ack) throws Exception;
}
