package com.qinyadan.risk.config.distributor;

import com.qinyadan.risk.contracts.release.RuntimeAck;
import com.qinyadan.risk.contracts.release.RuntimeCommand;

@FunctionalInterface
public interface RuntimeCommandHandler {
    RuntimeAck handle(RuntimeCommand command) throws Exception;
}
