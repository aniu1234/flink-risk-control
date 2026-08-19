# B5-03 Production Onboarding Saga

## Status

- `B5-03A`: implemented. Production onboarding request, approval/rejection, durable task steps and Temporal workflow dispatch are available.
- `B5-03B`: implemented. The independent worker executes resource routing, runtime profile compilation, initial release deployment, runtime ACK waiting, traffic activation and reverse compensation.

## Implemented boundary

1. A production request requires a `prod` environment and an `APPROVED` initial release.
2. `X-Request-Id` is the idempotency key for task creation.
3. Approval commits the business state first and marks `START_WORKFLOW` as runnable.
4. A dispatcher starts Temporal with stable workflow ID `riskflow-production-onboarding-{taskId}`.
5. Temporal start retries are bounded at five attempts; exhausted attempts block the task instead of silently opening traffic.
6. Production traffic opens only after the release reaches `ACTIVE`, which is driven by the existing multi-runtime ACK state machine.
7. Failed workflows compensate completed steps in reverse order and mark the task `FAILED`; an owned route is disabled rather than deleting shared infrastructure.

## Runtime configuration

```text
RISKFLOW_TEMPORAL_ENABLED=true
RISKFLOW_TEMPORAL_TARGET=127.0.0.1:7233
RISKFLOW_TEMPORAL_NAMESPACE=default
RISKFLOW_PRODUCTION_ONBOARDING_TASK_QUEUE=riskflow-production-onboarding
PRODUCTION_ONBOARDING_WORKER_ENABLED=true
RISKFLOW_CONTROL_BASE_URL=http://riskflow-control:8080
```

The control service uses Temporal Java SDK. It does not create middleware clients in the business application service.

## Compatibility and rollback

- No schema migration is required; existing `onboarding_task`, `onboarding_progress` and `onboarding_step` tables are reused.
- Disable `RISKFLOW_TEMPORAL_ENABLED` to stop new workflow dispatches without losing approved tasks.
- Rolling back application code leaves existing tasks visible and does not activate production traffic.
- No schema migration is required; the Saga reuses `resource_route`, `tenant_runtime_profile`, `onboarding_task`, `onboarding_progress` and `onboarding_step`.
