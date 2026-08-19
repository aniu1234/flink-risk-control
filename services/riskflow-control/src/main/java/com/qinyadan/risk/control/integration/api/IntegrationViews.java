package com.qinyadan.risk.control.integration.api;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class IntegrationViews {
    private IntegrationViews() {}

    public record AccessStatusView(
            String connectionState,
            LocalDateTime lastEventAt,
            String lastEventType,
            long events24h,
            long schemaErrors24h,
            double errorRate24h,
            double averageIngestLatencyMs,
            String managedChannelStatus,
            long activeWebhooks,
            long failedDeliveries24h,
            long readyConnectors) {}

    public record ManagedChannelView(
            String resourceRouteId,
            String mode,
            String status,
            String isolationLevel,
            String routingNamespace,
            Integer maxQps,
            String ingressTopic,
            String decisionFactTopic,
            String dlqTopic,
            String redisNamespace) {}

    public record DebugEventRequest(
            String eventId,
            String eventType,
            String subjectType,
            String subjectId,
            String schemaVersion,
            Long occurredAt,
            Map<String, Object> payload) {}

    public record WebhookRequest(
            String endpointName,
            String callbackUrl,
            List<String> eventTypes,
            String secretRef,
            Integer timeoutMs,
            Integer maxRetries,
            Boolean critical) {}

    public record WebhookView(
            String webhookId,
            String endpointName,
            String callbackUrl,
            List<String> eventTypes,
            String signatureAlgorithm,
            Integer timeoutMs,
            Integer maxRetries,
            boolean critical,
            String status,
            LocalDateTime createdAt) {}

    public record DeliveryView(
            String deliveryId,
            String webhookId,
            String eventType,
            String decisionId,
            String eventId,
            int retryCount,
            int maxRetryCount,
            Integer responseStatusCode,
            String deliveryStatus,
            String nextAction,
            LocalDateTime nextRetryAt,
            LocalDateTime deliveredAt,
            LocalDateTime createdAt) {}

    public record ConnectorRequest(
            String connectorName,
            String connectorType,
            String direction,
            Map<String, Object> config,
            String secretRef) {}

    public record ConnectorView(
            String connectorId,
            String connectorName,
            String connectorType,
            String direction,
            Map<String, Object> config,
            String secretRef,
            String status,
            String lastValidationStatus,
            LocalDateTime lastValidatedAt,
            String lastErrorCode,
            String lastErrorMessage,
            LocalDateTime createdAt) {}

    public record ConnectorValidationView(
            String connectorId,
            boolean valid,
            List<String> missingFields,
            String status,
            String message) {}
}
