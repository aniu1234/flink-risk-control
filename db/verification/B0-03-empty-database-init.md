# B0-03 Empty Database Initialization Record

- Date: 2026-08-18
- Database: MySQL 8.4
- Scope: empty, disposable container without a persistent volume
- Authoritative database: `riskflow_saas`

## Initialization order

1. `db/init/00-riskflow-schema.sql`
2. `db/init/10-runtime-compatibility.sql`
3. `db/init/20-runtime-support.sql`

## Result

- MySQL entrypoint completed and the server accepted connections.
- `riskflow_saas` contained 90 base tables after initialization.
- Verified current fields for `config_release`, `runtime_snapshot`, `outbox_event`, `runtime_snapshot_content`, `release_runtime_ack`, `decision_fact` and `usage_ledger`.
- Built and started `riskflow-control` against the initialized database.
- `POST /api/v1/tenants` returned HTTP 201 and inserted one tenant through the current MyBatis Entity/Mapper path.
- The application process and disposable database container were stopped after verification.

## Compatibility correction

The schema already used `riskflow_saas`, while several local defaults still used `flink_risk` or `riskflow`. B0-03 aligned the Control, Worker, Flink, Docker Compose environment example and Helm defaults to `riskflow_saas`.

No production or existing development database was modified.

