# B0-04 Existing Database Migration and Rollback Record

- Date: 2026-08-18
- Database: MySQL 8.4
- Scope: disposable container without a persistent volume
- Baseline: historical full Schema before runtime compatibility migrations

## Data fixture

The baseline contained one associated row in each of:

- `config_release`, including historical source/target snapshot fields.
- `runtime_snapshot`, linked to the release but without `workspace_id`.
- `outbox_event`, status `READY`, `send_count=2` and payload marker `preserve-me`.

## Migration execution

The following migrations were executed in version order twice:

1. `V20260818__release_runtime_ack.sql`
2. `V20260818_2__runtime_snapshot_workspace.sql`
3. `V20260818_3__align_runtime_schema.sql`

Both passes completed successfully. V1 and V2 were changed to query `information_schema` before adding columns or indexes, so reruns do not fail or duplicate objects.

## Post-migration assertions

- The existing release row count remained 1.
- Historical and current source/target snapshot fields contained identical values.
- Historical and current impact JSON both retained `existing`.
- The existing Outbox row count remained 1.
- `event_payload_json` and `payload_json` both retained `preserve-me`.
- Outbox status migrated from `READY` to `PENDING`; `send_count=2` backfilled to `retry_count=2`.
- Runtime snapshot `workspace_id` backfilled from its release.
- `runtime_snapshot_content` and `release_runtime_ack` existed.
- `idx_runtime_snapshot_scope_version` existed exactly once.

## Rollback execution

Executed `db/rollback/V20260818_3__align_runtime_schema.sql` after stopping the simulated new writer. This is the default non-destructive application rollback:

- Outbox status returned from `PENDING` to `READY`.
- The existing Outbox and Release row counts remained 1.
- Both old and new payload/snapshot fields remained populated.
- No column, table or index was dropped.

Destructive DDL contraction remains a separate maintenance-window operation documented per migration and is not part of automatic rollback.

No production or existing development database was modified.

