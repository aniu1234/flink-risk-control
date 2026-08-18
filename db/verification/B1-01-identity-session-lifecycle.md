# B1-01 Identity Session Lifecycle Verification

- Date: 2026-08-18
- Status: `DONE`
- Scope: trusted identity exchange, access token, refresh-token rotation and logout

## Code and tests

Command:

```bash
mvn -pl services/riskflow-control -am test
```

Result:

- Five reactor modules built successfully.
- Twelve tests passed with no failure or error.
- Refresh rotation tests cover successful scope-preserving token issuance and concurrent replay rejection.
- The refresh update is a parameterized atomic SQL statement guarded by the previous token hash and active-session state.

## Migration

The verification used an isolated `mysql:8.4` container and simulated a pre-B1 `identity_session` table by removing the additive columns before migration.

`V20260818_4__identity_session_refresh.sql` was executed twice. Results:

- `columns=5`
- `refresh_index=1`
- `baseline_rows=1`
- `refresh_hash_null=1`

This proves the migration is re-runnable and retains existing sessions. Existing sessions remain access-token compatible and obtain refresh capability only after a trusted sign-in.

## Contract

- OpenAPI parsed successfully.
- Contract version is `1.2.0`.
- Create session, refresh session and current-session logout paths are present.

The isolated MySQL container and volume were removed automatically after verification.
