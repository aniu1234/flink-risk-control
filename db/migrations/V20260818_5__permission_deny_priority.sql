-- B1-03: allow one ALLOW and one DENY definition for the same tenant permission code.
DROP PROCEDURE IF EXISTS riskflow_align_permission_effect_key;

DELIMITER $$
CREATE PROCEDURE riskflow_align_permission_effect_key()
BEGIN
  DECLARE key_columns VARCHAR(255);

  SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',')
    INTO key_columns
    FROM information_schema.statistics
   WHERE table_schema = DATABASE()
     AND table_name = 'tenant_permission'
     AND index_name = 'uk_tenant_permission_code';

  IF key_columns IS NULL THEN
    ALTER TABLE tenant_permission
      ADD UNIQUE KEY uk_tenant_permission_code (tenant_id, permission_code, effect);
  ELSEIF key_columns <> 'tenant_id,permission_code,effect' THEN
    ALTER TABLE tenant_permission DROP INDEX uk_tenant_permission_code;
    ALTER TABLE tenant_permission
      ADD UNIQUE KEY uk_tenant_permission_code (tenant_id, permission_code, effect);
  END IF;
END$$
DELIMITER ;

CALL riskflow_align_permission_effect_key();
DROP PROCEDURE IF EXISTS riskflow_align_permission_effect_key;
