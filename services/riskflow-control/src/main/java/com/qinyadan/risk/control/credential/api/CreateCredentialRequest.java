package com.qinyadan.risk.control.credential.api;

import java.time.LocalDateTime;
import java.util.List;

public record CreateCredentialRequest(String credentialName, String credentialType, List<String> scopes,
                                      Integer rateLimitPerMinute, Integer rateLimitPerHour,
                                      Integer rotateIntervalDays, LocalDateTime validTo, String reason) {
}
