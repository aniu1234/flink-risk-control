package com.qinyadan.risk.contracts.error;

/**
 * Cross-module error codes. Values are stable API and event contract fields.
 */
public enum ErrorCode {
    TENANT_CONTEXT_MISSING,
    TENANT_SCOPE_MISMATCH,
    IDEMPOTENCY_KEY_MISSING,
    SCHEMA_VERSION_UNSUPPORTED,
    RUNTIME_PROFILE_INVALID,
    RUNTIME_PROFILE_NOT_FOUND,
    RULE_COMPILATION_FAILED,
    DECISION_TIMEOUT,
    DECISION_DEGRADED,
    EVENT_REJECTED
}
