package com.qinyadan.risk.control.entitlement.infrastructure;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class UsageQueryRepository {
    private final JdbcTemplate jdbc;

    public UsageQueryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Long> totals(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String period) {
        String sql =
                "SELECT CASE WHEN metric_code='DECISION_COUNT' THEN 'decision.sync.request' ELSE metric_code END metric, "
                        + "COALESCE(SUM(CASE WHEN direction='REVERSE' THEN -quantity ELSE quantity END),0) quantity "
                        + "FROM usage_ledger WHERE tenant_id=? AND workspace_id=? AND app_id=? AND environment_id=? "
                        + "AND billing_period=? AND row_status='ACTIVE' "
                        + "AND metric_code IN ('decision.sync.request','DECISION_COUNT','event.ingested') GROUP BY metric";
        Map<String, Long> totals = new LinkedHashMap<>();
        jdbc.query(
                sql,
                (org.springframework.jdbc.core.RowCallbackHandler)
                        result ->
                                totals.put(
                                        result.getString("metric"),
                                        result.getBigDecimal("quantity")
                                                .max(BigDecimal.ZERO)
                                                .longValue()),
                tenantId,
                workspaceId,
                appId,
                environmentId,
                period);
        return totals;
    }
}
