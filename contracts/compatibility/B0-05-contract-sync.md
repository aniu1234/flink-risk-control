# B0-05 Contract Sync

- Date: 2026-08-18
- OpenAPI: `contracts/openapi/riskflow-control.yaml` 1.1.0
- AsyncAPI: `contracts/asyncapi/riskflow-events.yaml` 1.1.0
- JSON Schema major version: unchanged at v1

## Synchronized HTTP operations

OpenAPI now covers the synchronous decision endpoint and every strategy/release operation called by `frontend/src/api/control.ts`: rule-set list/create, rule list/create, rule-version list/create/validate, diagnostics, release list/create/validate/deploy and runtime ACK list. Runtime snapshot and runtime ACK callback operations implemented by the same controllers are also included.

The canonical `ErrorResponse` matches `GlobalExceptionHandler`: `timestamp`, HTTP `status`, stable `code` and safe `message`.

## Synchronized event operations

AsyncAPI now declares the Worker consumer group `riskflow-fact-writer-v1`, Analytics consumer group `riskflow-analytics-v1`, and their separate DLQ send operations. JSON Schema references were corrected from `asyncapi/` to `../json-schema/`.

## Compatibility conclusion

- No topic, HTTP path or existing field was removed or renamed.
- DecisionFact and EventEnvelope remain v1.
- JSON Schema now permits unknown optional fields, matching the additive compatibility policy for older consumers.
- Existing required DecisionFact fields and value constraints remain unchanged.
- This is a backward-compatible documentation and validator alignment; no data migration is required.

## Validation result

- OpenAPI paths parsed: 12.
- Frontend API operations covered: 13/13.
- AsyncAPI operations parsed: 6.
- JSON Schema documents parsed: 2.
- Internal and external `$ref` targets resolved successfully.
