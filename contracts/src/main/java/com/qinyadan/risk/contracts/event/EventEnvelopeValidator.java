package com.qinyadan.risk.contracts.event;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class EventEnvelopeValidator {
    private static final long MAX_FUTURE_SKEW_MILLIS = 300_000L;
    private static final Set<String> EVENT_TYPES = Set.of("LOGIN", "ORDER", "ACTIVITY");

    private EventEnvelopeValidator() {}

    public static List<EventValidationError> validate(EventEnvelope envelope, long nowMillis) {
        List<EventValidationError> errors = new ArrayList<>();
        if (envelope == null) {
            errors.add(error("EVENT_REQUIRED", "$", "event envelope is required"));
            return List.copyOf(errors);
        }
        required(errors, envelope.getEventId(), "eventId", "EVENT_ID_REQUIRED");
        required(errors, envelope.getTenantId(), "tenantId", "TENANT_ID_REQUIRED");
        required(errors, envelope.getWorkspaceId(), "workspaceId", "WORKSPACE_ID_REQUIRED");
        required(errors, envelope.getAppId(), "appId", "APP_ID_REQUIRED");
        required(errors, envelope.getEnvironment(), "environment", "ENVIRONMENT_REQUIRED");
        required(errors, envelope.getSubjectType(), "subjectType", "SUBJECT_TYPE_REQUIRED");
        required(errors, envelope.getSubjectId(), "subjectId", "SUBJECT_ID_REQUIRED");
        required(errors, envelope.getEventType(), "eventType", "EVENT_TYPE_REQUIRED");
        required(errors, envelope.getSchemaVersion(), "schemaVersion", "SCHEMA_VERSION_REQUIRED");
        if (envelope.getOccurredAt() <= 0) {
            errors.add(error("OCCURRED_AT_INVALID", "occurredAt", "occurredAt must be positive"));
        } else if (envelope.getOccurredAt() > nowMillis + MAX_FUTURE_SKEW_MILLIS) {
            errors.add(
                    error(
                            "OCCURRED_AT_IN_FUTURE",
                            "occurredAt",
                            "occurredAt exceeds allowed clock skew"));
        }
        if (!blank(envelope.getSchemaVersion()) && !"v1".equals(envelope.getSchemaVersion())) {
            errors.add(
                    error(
                            "SCHEMA_VERSION_UNSUPPORTED",
                            "schemaVersion",
                            "only event schema v1 is supported"));
        }
        String eventType = envelope.getEventType();
        if (!blank(eventType) && !EVENT_TYPES.contains(eventType)) {
            errors.add(
                    error(
                            "EVENT_TYPE_UNSUPPORTED",
                            "eventType",
                            "eventType is not supported by schema v1"));
        } else if (!blank(eventType)) {
            validatePayload(eventType, envelope.getPayload(), errors);
        }
        return List.copyOf(errors);
    }

    private static void validatePayload(
            String eventType, Map<String, Object> payload, List<EventValidationError> errors) {
        Map<String, Object> value = payload == null ? Map.of() : payload;
        switch (eventType) {
            case "LOGIN" -> {
                if (!(value.get("success") instanceof Boolean)) {
                    errors.add(
                            error(
                                    "LOGIN_SUCCESS_REQUIRED",
                                    "payload.success",
                                    "LOGIN payload.success must be boolean"));
                }
            }
            case "ORDER" -> {
                required(errors, value.get("orderId"), "payload.orderId", "ORDER_ID_REQUIRED");
                Object amount = value.get("amount");
                if (!(amount instanceof Number) || new BigDecimal(amount.toString()).signum() < 0) {
                    errors.add(
                            error(
                                    "ORDER_AMOUNT_INVALID",
                                    "payload.amount",
                                    "ORDER payload.amount must be a non-negative number"));
                }
            }
            case "ACTIVITY" -> {
                required(
                        errors,
                        value.get("activityId"),
                        "payload.activityId",
                        "ACTIVITY_ID_REQUIRED");
                required(
                        errors,
                        value.get("actionType"),
                        "payload.actionType",
                        "ACTION_TYPE_REQUIRED");
            }
            default -> throw new IllegalStateException("unreachable event type " + eventType);
        }
    }

    private static void required(
            List<EventValidationError> errors, Object value, String field, String code) {
        if (value == null || value instanceof String text && blank(text)) {
            errors.add(error(code, field, field + " must not be blank"));
        }
    }

    private static EventValidationError error(String code, String field, String message) {
        return new EventValidationError(code, field, message);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
