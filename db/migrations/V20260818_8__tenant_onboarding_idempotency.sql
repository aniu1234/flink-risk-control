-- B5-01: enforce one onboarding provisioning effect per external request ID.
DROP PROCEDURE IF EXISTS riskflow_add_onboarding_idempotency;

DELIMITER $$
CREATE PROCEDURE riskflow_add_onboarding_idempotency()
BEGIN
  IF NOT EXISTS (
    SELECT 1
      FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND table_name = 'onboarding_task'
       AND index_name = 'uk_onboarding_source_request'
  ) THEN
    ALTER TABLE onboarding_task
      ADD UNIQUE KEY uk_onboarding_source_request (source_request_id);
  END IF;
END$$
DELIMITER ;

CALL riskflow_add_onboarding_idempotency();
DROP PROCEDURE IF EXISTS riskflow_add_onboarding_idempotency;
