package com.qinyadan.risk.control.identity.api;

import java.time.LocalDateTime;

public record MfaStatusView(
        boolean enabled, String factorId, String factorName, LocalDateTime lastUsedAt) {}
