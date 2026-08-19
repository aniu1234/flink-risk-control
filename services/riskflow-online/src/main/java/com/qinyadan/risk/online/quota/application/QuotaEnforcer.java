package com.qinyadan.risk.online.quota.application;

import com.qinyadan.risk.contracts.decision.DecisionRequest;
import com.qinyadan.risk.online.quota.domain.QuotaPolicy;

@FunctionalInterface
public interface QuotaEnforcer {
    void consume(DecisionRequest request, QuotaPolicy policy);
}
