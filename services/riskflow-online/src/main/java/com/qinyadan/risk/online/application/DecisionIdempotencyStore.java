package com.qinyadan.risk.online.application;

import com.qinyadan.risk.contracts.decision.DecisionRequest;
import com.qinyadan.risk.contracts.decision.DecisionResponse;

import java.util.function.Supplier;

/** Application port for tenant-scoped synchronous decision idempotency. */
public interface DecisionIdempotencyStore {
    DecisionResponse executeOnce(DecisionRequest request, Supplier<DecisionResponse> decision);
}
