package com.qinyadan.risk.analytics.api;

import com.qinyadan.risk.analytics.domain.AnalyticsScope;
import com.qinyadan.risk.analytics.infrastructure.ClickHouseDecisionRepository;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(
        "/internal/v1/analytics/tenants/{tenantId}/workspaces/{workspaceId}/apps/{appId}/environments/{environment}")
public class AnalyticsController {
    private final ClickHouseDecisionRepository repository;

    public AnalyticsController(ClickHouseDecisionRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/decision-summary")
    public DecisionSummaryView summary(
            @PathVariable String tenantId,
            @PathVariable String workspaceId,
            @PathVariable String appId,
            @PathVariable String environment,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return repository.summary(
                new AnalyticsScope(tenantId, workspaceId, appId, environment), from, to);
    }
}
