-- Default non-destructive application rollback companion for V20260818_3.
-- Run only after new-version Outbox writers and dispatchers have stopped.
-- New columns and copied payloads are intentionally retained.
START TRANSACTION;

UPDATE outbox_event
SET status = CASE status
  WHEN 'PENDING' THEN 'READY'
  WHEN 'RETRYING' THEN 'PROCESSING'
  WHEN 'FAILED' THEN 'DEAD_LETTER'
  ELSE status
END;

COMMIT;

