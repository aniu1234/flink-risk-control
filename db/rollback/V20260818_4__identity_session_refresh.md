# V20260818_4 identity session refresh rollback

## Compatibility

- The migration is additive and can be executed repeatedly.
- Existing access-token sessions keep working because all new columns are nullable.
- Existing sessions do not receive a refresh token; users obtain one on their next trusted sign-in.
- Refresh tokens are opaque and only their SHA-256 digest is stored.

## Application rollback

Roll back the application first. The previous application version ignores the added columns, so retaining them is the preferred non-destructive rollback.

## Optional schema cleanup

Only after all B1 application versions have been removed and no refresh sessions remain, an operator may drop `uk_identity_session_refresh` and the five added columns. This cleanup is intentionally not automated because it destroys active refresh sessions.
