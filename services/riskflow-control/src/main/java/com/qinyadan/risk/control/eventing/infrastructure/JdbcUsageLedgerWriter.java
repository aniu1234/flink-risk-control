package com.qinyadan.risk.control.eventing.infrastructure;

import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.control.eventing.application.UsageLedgerWriter;
import com.qinyadan.risk.platform.id.RiskIds;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.YearMonth;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcUsageLedgerWriter implements UsageLedgerWriter {
    private final JdbcTemplate jdbc;

    public JdbcUsageLedgerWriter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void appendAcceptedEvent(EventEnvelope event, LocalDateTime acceptedAt) {
        YearMonth period = YearMonth.from(acceptedAt);
        Timestamp happenedAt = Timestamp.valueOf(acceptedAt);
        jdbc.update(
                "INSERT IGNORE INTO usage_ledger (usage_event_id,tenant_id,workspace_id,app_id,environment_id,"
                        + "billing_period,billing_period_start,billing_period_end,metric_code,aggregation_level,quantity,unit,direction,"
                        + "metric_window_start,metric_window_end,source_type,source_event_id,source_ref_id,happened_at,idempotency_key,"
                        + "request_id,row_status,row_version) VALUES (?,?,?,?,?,?,?,?,?,'DAY',1,'COUNT','ADD',?,?,'INGESTION',?,?,?,?,?,'ACTIVE',1)",
                RiskIds.usageEventId(),
                event.getTenantId(),
                event.getWorkspaceId(),
                event.getAppId(),
                event.getEnvironment(),
                period.toString(),
                Date.valueOf(period.atDay(1)),
                Date.valueOf(period.atEndOfMonth()),
                "event.ingested",
                happenedAt,
                happenedAt,
                event.getEventId(),
                event.getEventId(),
                happenedAt,
                "event-ingested:" + event.getEventId(),
                event.getRequestId());
    }
}
