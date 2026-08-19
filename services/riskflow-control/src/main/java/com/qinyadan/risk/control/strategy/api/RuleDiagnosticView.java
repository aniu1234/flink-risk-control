package com.qinyadan.risk.control.strategy.api;

public record RuleDiagnosticView(
        boolean valid,
        Boolean matched,
        long durationMicros,
        String errorCode,
        String errorMessage) {}
