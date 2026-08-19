package com.qinyadan.risk.analytics.api;

import java.math.BigDecimal;
import java.time.Instant;

public record DecisionSummaryView(
        long decisionCount,
        long highRiskCount,
        long blockedCount,
        BigDecimal averageRiskScore,
        Instant from,
        Instant to) {}
