# P0-OPS-A Risk Operations Backend

## Status

- `P0-OPS-A`: implemented. Decision search/detail, rule-hit explanation, case creation and transitions, manual feedback, business disposition callbacks and decision/case tags are available.
- `P0-OPS-B`: planned. The console list/detail/review/case UI will consume the generated Risk Operations API types.

## Invariants

1. Every query includes tenant, workspace, app and environment scope where the source table supports it.
2. Decision facts remain immutable; operational actions are written to disposition, feedback, case and tag tables.
3. Write requests require `X-Request-Id`; the operator identity is derived from the verified tenant session. The API no longer accepts a client-supplied operator header.
4. Disposition callbacks use `(tenantId, decisionId, idempotencyId)` for idempotency.
5. Case transitions use optimistic locking and reject stale updates.
6. Closed cases cannot be reopened; closing requires a final decision and reason.
7. Sensitive subject identifiers are represented only by existing hashes.

## Database delivery

- Forward migration: `db/migrations/V20260819__risk_operations_relations.sql`
- Rollback: `db/rollback/V20260819__risk_operations_relations.sql`
- Docker initialization: `db/init/30-risk-operations.sql`
- Compatibility: additive tables only; existing decision, case, feedback and disposition rows are unchanged.

## Contract

`contracts/openapi/riskflow-operations.yaml` is OpenAPI 3.1. The frontend generation and CI drift gate cover its generated TypeScript file.
