package com.qinyadan.risk.control.strategy.api;

import com.qinyadan.risk.control.identity.api.RequirePermission;
import com.qinyadan.risk.control.strategy.api.StrategyViews.RuleSetView;
import com.qinyadan.risk.control.strategy.api.StrategyViews.RuleVersionView;
import com.qinyadan.risk.control.strategy.api.StrategyViews.RuleView;
import com.qinyadan.risk.control.strategy.application.RuleDiagnosticApplicationService;
import com.qinyadan.risk.control.strategy.application.StrategyApplicationService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(
        "/api/v1/tenants/{tenantId}/workspaces/{workspaceId}/apps/{appId}/environments/{environmentId}/rule-sets")
public class StrategyController {
    private final StrategyApplicationService strategyApplicationService;
    private final RuleDiagnosticApplicationService diagnosticApplicationService;

    public StrategyController(
            StrategyApplicationService strategyApplicationService,
            RuleDiagnosticApplicationService diagnosticApplicationService) {
        this.strategyApplicationService = strategyApplicationService;
        this.diagnosticApplicationService = diagnosticApplicationService;
    }

    @PostMapping("/diagnostics")
    @RequirePermission("strategy.rule_version.validate")
    public RuleDiagnosticView diagnose(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @RequestBody RuleDiagnosticRequest request) {
        return diagnosticApplicationService.diagnose(
                tenantId, workspaceId, appId, environmentId, request);
    }

    @GetMapping
    @RequirePermission("strategy.rule_set.read")
    public List<RuleSetView> listRuleSets(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId) {
        return strategyApplicationService.listRuleSets(tenantId, workspaceId, appId, environmentId);
    }

    @PostMapping
    @RequirePermission("strategy.rule_set.write")
    public ResponseEntity<RuleSetView> createRuleSet(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @RequestBody CreateRuleSetRequest request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        strategyApplicationService.createRuleSet(
                                tenantId,
                                workspaceId,
                                appId,
                                environmentId,
                                request,
                                operatorId,
                                requestId,
                                traceId));
    }

    @GetMapping("/{ruleSetId}")
    @RequirePermission("strategy.rule_set.read")
    public RuleSetView getRuleSet(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String ruleSetId) {
        return strategyApplicationService.getRuleSet(
                tenantId, workspaceId, appId, environmentId, ruleSetId);
    }

    @PostMapping("/{ruleSetId}/rules")
    @RequirePermission("strategy.rule.write")
    public ResponseEntity<RuleView> createRule(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String ruleSetId,
            @RequestBody CreateRuleRequest request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        strategyApplicationService.createRule(
                                tenantId,
                                workspaceId,
                                appId,
                                environmentId,
                                ruleSetId,
                                request,
                                operatorId,
                                requestId,
                                traceId));
    }

    @GetMapping("/{ruleSetId}/rules")
    @RequirePermission("strategy.rule.read")
    public List<RuleView> listRules(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String ruleSetId) {
        return strategyApplicationService.listRules(
                tenantId, workspaceId, appId, environmentId, ruleSetId);
    }

    @PostMapping("/{ruleSetId}/rules/{ruleId}/versions")
    @RequirePermission("strategy.rule_version.write")
    public ResponseEntity<RuleVersionView> createVersion(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String ruleSetId,
            @PathVariable String ruleId,
            @RequestBody CreateRuleVersionRequest request,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        strategyApplicationService.createVersion(
                                tenantId,
                                workspaceId,
                                appId,
                                environmentId,
                                ruleSetId,
                                ruleId,
                                request,
                                operatorId,
                                requestId,
                                traceId));
    }

    @GetMapping("/{ruleSetId}/rules/{ruleId}/versions")
    @RequirePermission("strategy.rule_version.read")
    public List<RuleVersionView> listVersions(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String ruleSetId,
            @PathVariable String ruleId) {
        return strategyApplicationService.listVersions(
                tenantId, workspaceId, appId, environmentId, ruleSetId, ruleId);
    }

    @PostMapping("/{ruleSetId}/rules/{ruleId}/versions/{versionNo}/validate")
    @RequirePermission("strategy.rule_version.validate")
    public RuleVersionView validateVersion(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String ruleSetId,
            @PathVariable String ruleId,
            @PathVariable long versionNo,
            @RequestHeader(value = "X-Operator-Id", required = false) String operatorId,
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return strategyApplicationService.validateVersion(
                tenantId,
                workspaceId,
                appId,
                environmentId,
                ruleSetId,
                ruleId,
                versionNo,
                operatorId,
                requestId,
                traceId);
    }
}
