-- B2-03: align the legacy release Outbox with the canonical SDK dispatcher model.
DROP PROCEDURE IF EXISTS riskflow_align_outbox;

DELIMITER $$
CREATE PROCEDURE riskflow_align_outbox()
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'event_payload_json'
  ) THEN
    ALTER TABLE outbox_event ADD COLUMN event_payload_json JSON NULL AFTER event_type;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'topic_hint'
  ) THEN
    ALTER TABLE outbox_event ADD COLUMN topic_hint VARCHAR(128) NULL AFTER event_key;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'partition_hint'
  ) THEN
    ALTER TABLE outbox_event ADD COLUMN partition_hint INT NULL AFTER topic_hint;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'send_count'
  ) THEN
    ALTER TABLE outbox_event ADD COLUMN send_count INT UNSIGNED NOT NULL DEFAULT 0 AFTER status;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'max_send_count'
  ) THEN
    ALTER TABLE outbox_event ADD COLUMN max_send_count INT UNSIGNED NOT NULL DEFAULT 10 AFTER send_count;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'next_send_at'
  ) THEN
    ALTER TABLE outbox_event ADD COLUMN next_send_at DATETIME(6) NULL AFTER max_send_count;
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'payload_json'
  ) THEN
    UPDATE outbox_event
       SET event_payload_json = payload_json
     WHERE event_payload_json IS NULL;
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'retry_count'
  ) THEN
    UPDATE outbox_event SET send_count = GREATEST(send_count, retry_count);
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'available_at'
  ) THEN
    UPDATE outbox_event SET next_send_at = COALESCE(next_send_at, available_at, created_at);
  ELSE
    UPDATE outbox_event SET next_send_at = COALESCE(next_send_at, created_at);
  END IF;

  UPDATE outbox_event
     SET status = CASE status
       WHEN 'PENDING' THEN 'READY'
       WHEN 'RETRYING' THEN 'FAILED'
       ELSE status
     END;

  ALTER TABLE outbox_event
    MODIFY COLUMN event_payload_json JSON NOT NULL,
    MODIFY COLUMN status ENUM('READY','PROCESSING','SENT','FAILED','DEAD_LETTER') NOT NULL DEFAULT 'READY';

  IF EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'payload_json'
  ) THEN
    ALTER TABLE outbox_event DROP COLUMN payload_json;
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'available_at'
  ) THEN
    ALTER TABLE outbox_event DROP COLUMN available_at;
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'published_at'
  ) THEN
    ALTER TABLE outbox_event DROP COLUMN published_at;
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'outbox_event'
       AND column_name = 'retry_count'
  ) THEN
    ALTER TABLE outbox_event DROP COLUMN retry_count;
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND table_name = 'outbox_event'
       AND index_name = 'uk_outbox_key'
  ) THEN
    ALTER TABLE outbox_event DROP INDEX uk_outbox_key;
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND table_name = 'outbox_event'
       AND index_name = 'uk_outbox_event_key'
  ) THEN
    ALTER TABLE outbox_event DROP INDEX uk_outbox_event_key;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND table_name = 'outbox_event'
       AND index_name = 'uk_outbox_aggregate_event'
  ) THEN
    ALTER TABLE outbox_event
      ADD UNIQUE KEY uk_outbox_aggregate_event
        (tenant_id, aggregate_type, aggregate_id, event_type);
  END IF;
END$$
DELIMITER ;

CALL riskflow_align_outbox();
DROP PROCEDURE IF EXISTS riskflow_align_outbox;
