CREATE DATABASE IF NOT EXISTS riskflow;

CREATE TABLE IF NOT EXISTS riskflow.decision_fact_projection
(
    decision_id String,
    event_id String,
    tenant_id String,
    workspace_id String,
    app_id String,
    environment LowCardinality(String),
    subject_id_hash String,
    runtime_profile_version String,
    risk_level LowCardinality(String),
    risk_score UInt16,
    action LowCardinality(String),
    matched_rule_ids String,
    explanation_json String,
    occurred_at DateTime64(3, 'UTC'),
    decided_at DateTime64(3, 'UTC'),
    ingested_at DateTime64(3, 'UTC')
)
ENGINE = ReplacingMergeTree(ingested_at)
PARTITION BY toYYYYMM(decided_at)
ORDER BY (tenant_id, workspace_id, app_id, environment, decision_id)
TTL decided_at + INTERVAL 365 DAY DELETE;
