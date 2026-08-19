package com.qinyadan.risk.control.integration.api;

import com.qinyadan.risk.contracts.event.EventIngestReceipt;
import com.qinyadan.risk.control.identity.api.RequirePermission;
import com.qinyadan.risk.control.integration.application.IntegrationApplicationService;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(
        "/api/v1/tenants/{tenantId}/workspaces/{workspaceId}/applications/{appId}/environments/{environmentId}/integrations")
public class DeveloperIntegrationController {
    private final IntegrationApplicationService service;

    @GetMapping("/status")
    @RequirePermission("strategy.rule_set.read")
    public IntegrationViews.AccessStatusView status(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId) {
        return service.status(scope(tenantId, workspaceId, appId, environmentId));
    }

    @GetMapping("/managed-channel")
    @RequirePermission("strategy.rule_set.read")
    public IntegrationViews.ManagedChannelView channel(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId) {
        return service.managedChannel(scope(tenantId, workspaceId, appId, environmentId));
    }

    @PostMapping("/debug-events")
    @RequirePermission("strategy.rule_set.read")
    public EventIngestReceipt debug(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @RequestBody IntegrationViews.DebugEventRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return service.debugEvent(
                scope(tenantId, workspaceId, appId, environmentId), request, requestId, traceId);
    }

    @GetMapping("/webhooks")
    @RequirePermission("strategy.rule_set.read")
    public List<IntegrationViews.WebhookView> webhooks(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId) {
        return service.webhooks(scope(tenantId, workspaceId, appId, environmentId));
    }

    @PostMapping("/webhooks")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission("tenant.write")
    public IntegrationViews.WebhookView createWebhook(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @RequestBody IntegrationViews.WebhookRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return service.createWebhook(
                scope(tenantId, workspaceId, appId, environmentId), request, requestId, traceId);
    }

    @PostMapping("/webhooks/{webhookId}/actions/{action}")
    @RequirePermission("tenant.write")
    public IntegrationViews.WebhookView webhookAction(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String webhookId,
            @PathVariable String action) {
        return service.webhookAction(
                scope(tenantId, workspaceId, appId, environmentId), webhookId, action);
    }

    @GetMapping("/webhook-deliveries")
    @RequirePermission("strategy.rule_set.read")
    public List<IntegrationViews.DeliveryView> deliveries(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId) {
        return service.deliveries(scope(tenantId, workspaceId, appId, environmentId));
    }

    @PostMapping("/webhook-deliveries/{deliveryId}/retry")
    @RequirePermission("tenant.write")
    public IntegrationViews.DeliveryView retry(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String deliveryId) {
        return service.retryDelivery(
                scope(tenantId, workspaceId, appId, environmentId), deliveryId);
    }

    @GetMapping("/connectors")
    @RequirePermission("strategy.rule_set.read")
    public List<IntegrationViews.ConnectorView> connectors(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId) {
        return service.connectors(scope(tenantId, workspaceId, appId, environmentId));
    }

    @PostMapping("/connectors")
    @ResponseStatus(HttpStatus.CREATED)
    @RequirePermission("tenant.write")
    public IntegrationViews.ConnectorView createConnector(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @RequestBody IntegrationViews.ConnectorRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return service.createConnector(
                scope(tenantId, workspaceId, appId, environmentId), request, requestId, traceId);
    }

    @PostMapping("/connectors/{connectorId}/validate")
    @RequirePermission("tenant.write")
    public IntegrationViews.ConnectorValidationView validate(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String connectorId) {
        return service.validateConnector(
                scope(tenantId, workspaceId, appId, environmentId), connectorId);
    }

    private IntegrationApplicationService.Scope scope(
            String tenantId, String workspaceId, String appId, String environmentId) {
        return service.requireScope(
                tenantId, workspaceId, appId, environmentId, TenantContextHolder.get());
    }
}
