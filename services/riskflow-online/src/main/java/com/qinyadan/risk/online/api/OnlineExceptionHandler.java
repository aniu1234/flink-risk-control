package com.qinyadan.risk.online.api;

import com.qinyadan.risk.online.application.DecisionAccessDeniedException;
import com.qinyadan.risk.online.application.DecisionAuthenticationException;
import com.qinyadan.risk.online.application.EventIngestConflictException;
import com.qinyadan.risk.online.application.EventIngestNotFoundException;
import com.qinyadan.risk.online.quota.application.QuotaExceededException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class OnlineExceptionHandler {
    @ExceptionHandler(DecisionAuthenticationException.class)
    public ResponseEntity<Map<String, Object>> unauthorized() {
        return response(
                HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIAL", "credential is missing or invalid");
    }

    @ExceptionHandler(DecisionAccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> forbidden(DecisionAccessDeniedException failure) {
        return response(HttpStatus.FORBIDDEN, "SCOPE_FORBIDDEN", failure.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> badRequest(IllegalArgumentException failure) {
        return response(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", failure.getMessage());
    }

    @ExceptionHandler(EventIngestNotFoundException.class)
    public ResponseEntity<Map<String, Object>> notFound() {
        return response(
                HttpStatus.NOT_FOUND, "EVENT_NOT_FOUND", "event ingest record was not found");
    }

    @ExceptionHandler(EventIngestConflictException.class)
    public ResponseEntity<Map<String, Object>> conflict() {
        return response(
                HttpStatus.CONFLICT,
                "EVENT_REPLAY_CONFLICT",
                "event cannot be replayed from its current state");
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> unavailable() {
        return response(
                HttpStatus.SERVICE_UNAVAILABLE,
                "DECISION_UNAVAILABLE",
                "decision service is unavailable");
    }

    @ExceptionHandler(QuotaExceededException.class)
    public ResponseEntity<Map<String, Object>> quotaExceeded(QuotaExceededException failure) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
        body.put("code", "QUOTA_EXCEEDED");
        body.put("message", failure.getMessage());
        body.put("metricCode", failure.getMetricCode());
        body.put("policy", failure.getPolicy());
        body.put("used", failure.getUsed());
        body.put("limit", failure.getLimit());
        body.put("retryAfterSeconds", failure.getRetryAfterSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(failure.getRetryAfterSeconds()))
                .body(body);
    }

    private static ResponseEntity<Map<String, Object>> response(
            HttpStatus status, String code, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status.value());
        body.put("code", code);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
