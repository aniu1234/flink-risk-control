package com.qinyadan.risk.control.riskops.api;

import com.qinyadan.risk.control.identity.api.RequirePermission;
import com.qinyadan.risk.control.riskops.api.RiskOperationRequests.*;
import com.qinyadan.risk.control.riskops.application.RiskOperationApplicationService;
import com.qinyadan.risk.control.riskops.domain.RiskOperationModels.*;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(
        "/api/v1/tenants/{tenantId}/workspaces/{workspaceId}/apps/{appId}/environments/{environmentId}/risk-operations")
public class RiskOperationController {
    private final RiskOperationApplicationService service;

    public RiskOperationController(RiskOperationApplicationService service) {
        this.service = service;
    }

    @GetMapping("/decisions")
    @RequirePermission("strategy.rule_set.read")
    public RiskOperationViews.DecisionPage decisions(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @RequestParam(required = false) String riskLevel,
            @RequestParam(required = false) String finalAction,
            @RequestParam(required = false) String decisionStatus,
            @RequestParam(required = false) String subjectIdHash,
            @RequestParam(required = false) LocalDateTime from,
            @RequestParam(required = false) LocalDateTime to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return service.listDecisions(
                scope(tenantId, workspaceId, appId, environmentId),
                riskLevel,
                finalAction,
                decisionStatus,
                subjectIdHash,
                from,
                to,
                page,
                pageSize);
    }

    @GetMapping("/decisions/{decisionId}")
    @RequirePermission("strategy.rule_set.read")
    public RiskOperationViews.DecisionDetail decision(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String decisionId) {
        return service.decisionDetail(
                scope(tenantId, workspaceId, appId, environmentId), decisionId);
    }

    @PostMapping("/decisions/{decisionId}/cases")
    @RequirePermission("strategy.rule_set.write")
    public ResponseEntity<RiskOperationViews.RiskCase> createCase(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String decisionId,
            @RequestBody CreateCase request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        service.createCase(
                                scope(tenantId, workspaceId, appId, environmentId),
                                decisionId,
                                request,
                                operatorId,
                                requestId,
                                traceId));
    }

    @PostMapping("/decisions/{decisionId}/feedback")
    @RequirePermission("strategy.rule_set.write")
    public ResponseEntity<RiskOperationViews.Feedback> feedback(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String decisionId,
            @RequestBody CreateFeedback request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        service.createFeedback(
                                scope(tenantId, workspaceId, appId, environmentId),
                                decisionId,
                                request,
                                operatorId,
                                requestId,
                                traceId));
    }

    @PostMapping("/decisions/{decisionId}/dispositions")
    @RequirePermission("strategy.rule_set.write")
    public ResponseEntity<RiskOperationViews.Disposition> disposition(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String decisionId,
            @RequestBody CreateDisposition request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        service.createDisposition(
                                scope(tenantId, workspaceId, appId, environmentId),
                                decisionId,
                                request,
                                operatorId,
                                requestId,
                                traceId));
    }

    @PostMapping("/decisions/{decisionId}/tags")
    @RequirePermission("strategy.rule_set.write")
    public ResponseEntity<RiskOperationViews.Tag> decisionTag(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String decisionId,
            @RequestBody AddTag request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        service.addDecisionTag(
                                scope(tenantId, workspaceId, appId, environmentId),
                                decisionId,
                                request,
                                operatorId,
                                requestId,
                                traceId));
    }

    @GetMapping("/cases")
    @RequirePermission("strategy.rule_set.read")
    public RiskOperationViews.CasePage cases(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String assignedTo,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize) {
        return service.listCases(
                scope(tenantId, workspaceId, appId, environmentId),
                status,
                priority,
                assignedTo,
                page,
                pageSize);
    }

    @GetMapping("/cases/{caseId}")
    @RequirePermission("strategy.rule_set.read")
    public RiskOperationViews.CaseDetail riskCase(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String caseId) {
        return service.caseDetail(scope(tenantId, workspaceId, appId, environmentId), caseId);
    }

    @PostMapping("/cases/{caseId}/transitions")
    @RequirePermission("strategy.rule_set.write")
    public RiskOperationViews.RiskCase transition(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String caseId,
            @RequestBody TransitionCase request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return service.transitionCase(
                scope(tenantId, workspaceId, appId, environmentId),
                caseId,
                request,
                operatorId,
                requestId,
                traceId);
    }

    @PostMapping("/cases/{caseId}/tags")
    @RequirePermission("strategy.rule_set.write")
    public ResponseEntity<RiskOperationViews.Tag> caseTag(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String caseId,
            @RequestBody AddTag request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        service.addCaseTag(
                                scope(tenantId, workspaceId, appId, environmentId),
                                caseId,
                                request,
                                operatorId,
                                requestId,
                                traceId));
    }

    private static Scope scope(
            String tenantId, String workspaceId, String appId, String environmentId) {
        return new Scope(tenantId, workspaceId, appId, environmentId);
    }
}
