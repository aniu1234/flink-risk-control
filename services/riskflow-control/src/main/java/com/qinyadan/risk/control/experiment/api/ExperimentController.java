package com.qinyadan.risk.control.experiment.api;

import com.qinyadan.risk.contracts.experiment.EvaluationFact;
import com.qinyadan.risk.control.experiment.api.ExperimentRequests.CreateDatasetRequest;
import com.qinyadan.risk.control.experiment.api.ExperimentRequests.CreateReplayRunRequest;
import com.qinyadan.risk.control.experiment.api.ExperimentRequests.RunSimulationRequest;
import com.qinyadan.risk.control.experiment.api.ExperimentViews.DatasetView;
import com.qinyadan.risk.control.experiment.api.ExperimentViews.RunView;
import com.qinyadan.risk.control.experiment.api.ExperimentViews.SimulationView;
import com.qinyadan.risk.control.experiment.application.ExperimentApplicationService;
import com.qinyadan.risk.control.identity.api.RequirePermission;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping(
        "/api/v1/tenants/{tenantId}/workspaces/{workspaceId}/apps/{appId}/environments/{environmentId}/experiments")
public class ExperimentController {
    private final ExperimentApplicationService applicationService;

    @PostMapping("/datasets")
    @RequirePermission("strategy.rule_version.validate")
    public ResponseEntity<DatasetView> createDataset(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @RequestBody CreateDatasetRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        applicationService.createDataset(
                                tenantId,
                                workspaceId,
                                appId,
                                environmentId,
                                request,
                                requestId,
                                traceId));
    }

    @GetMapping("/datasets")
    @RequirePermission("strategy.rule_set.read")
    public List<DatasetView> listDatasets(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId) {
        return applicationService.listDatasets(tenantId, workspaceId, appId, environmentId);
    }

    @PostMapping("/simulations")
    @RequirePermission("strategy.rule_version.validate")
    public SimulationView simulate(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @RequestBody RunSimulationRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return applicationService.simulate(
                tenantId, workspaceId, appId, environmentId, request, requestId, traceId);
    }

    @PostMapping("/replay-runs")
    @RequirePermission("strategy.rule_version.validate")
    public ResponseEntity<RunView> createReplayRun(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @RequestBody CreateReplayRunRequest request,
            @RequestHeader("X-Request-Id") String requestId,
            @RequestHeader(value = "X-Trace-Id", required = false) String traceId) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(
                        applicationService.createReplayRun(
                                tenantId,
                                workspaceId,
                                appId,
                                environmentId,
                                request,
                                requestId,
                                traceId));
    }

    @GetMapping("/runs")
    @RequirePermission("strategy.rule_set.read")
    public List<RunView> listRuns(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId) {
        return applicationService.listRuns(tenantId, workspaceId, appId, environmentId);
    }

    @GetMapping("/runs/{experimentRunId}/facts")
    @RequirePermission("strategy.rule_set.read")
    public List<EvaluationFact> listFacts(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environmentId,
            @PathVariable String experimentRunId) {
        return applicationService.listFacts(
                tenantId, workspaceId, appId, environmentId, experimentRunId);
    }
}
