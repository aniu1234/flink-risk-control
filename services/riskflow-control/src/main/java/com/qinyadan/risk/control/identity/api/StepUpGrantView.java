package com.qinyadan.risk.control.identity.api;

import java.time.LocalDateTime;

public record StepUpGrantView(String token, String action, LocalDateTime expiresAt) { }
