-- B1-04: reject repeated sensitive operations before a secret can be displayed twice.
DROP PROCEDURE IF EXISTS riskflow_add_credential_audit_idempotency;

DELIMITER $$
CREATE PROCEDURE riskflow_add_credential_audit_idempotency()
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.statistics
     WHERE table_schema = DATABASE()
       AND table_name = 'audit_log'
       AND index_name = 'uk_audit_tenant_operation_request'
  ) THEN
    ALTER TABLE audit_log
      ADD UNIQUE KEY uk_audit_tenant_operation_request (tenant_id, operation, request_id);
  END IF;
END$$
DELIMITER ;

CALL riskflow_add_credential_audit_idempotency();
DROP PROCEDURE IF EXISTS riskflow_add_credential_audit_idempotency;
