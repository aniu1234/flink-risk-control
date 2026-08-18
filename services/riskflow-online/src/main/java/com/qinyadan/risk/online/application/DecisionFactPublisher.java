package com.qinyadan.risk.online.application;

import com.qinyadan.risk.contracts.decision.DecisionFact;

public interface DecisionFactPublisher {
    void publish(DecisionFact fact);
}
