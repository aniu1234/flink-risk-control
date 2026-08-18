# B0-06 Local Infrastructure Smoke

- Date: 2026-08-18
- Status: `DONE`
- Compose project: `riskflow-b006`
- Command: `bash scripts/infra-smoke.sh`
- Cleanup: passed; the script executed `docker compose down --volumes --remove-orphans`

## Runtime matrix

| Dependency | Image | Acceptance result |
| --- | --- | --- |
| MySQL | `mysql:8.4` | healthy; `riskflow_saas` initialized with 90 tables |
| Redis | `redis:8.2-alpine` | healthy; authenticated `PING` returned `PONG` |
| Kafka | `confluentinc/cp-kafka:8.1.4` | healthy; contract topics initialized |
| ClickHouse | `clickhouse/clickhouse-server:26.3-alpine` | healthy; `riskflow.decision_fact_projection` exists |

## Contract topics

The smoke asserted these required topics:

- `risk.event.ingest.v1`
- `risk.decision.fact.v1`
- `risk.decision.fact.dlq.v1`
- `risk.analytics.projection.dlq.v1`
- `riskflow.config.commands`

The initializer also provisions compatibility topics used by the current Flink demo jobs. Topic creation is idempotent and uses the Kafka SDK distribution's `kafka-topics` CLI.

## Isolation and fixes

- The acceptance stack uses configurable high host ports so it can run beside a developer's regular local services.
- ClickHouse health checks authenticate with the configured SDK client instead of calling an unauthenticated HTTP endpoint.
- `kafka-init` is a one-shot Compose service with an explicit completion timeout and exit-code assertion.
- Set `KEEP_RUNNING=1` only when the isolated stack needs to remain available for manual diagnostics.

