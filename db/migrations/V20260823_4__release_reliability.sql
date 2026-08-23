-- Expand-only release reliability baseline. Re-runnable on MySQL 8.
DROP PROCEDURE IF EXISTS riskflow_v20260823_4_add_column_if_missing;
DELIMITER $$
CREATE PROCEDURE riskflow_v20260823_4_add_column_if_missing(
  IN p_table VARCHAR(64), IN p_column VARCHAR(64), IN p_definition VARCHAR(512)
)
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = p_table AND column_name = p_column
  ) THEN
    SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_definition);
    PREPARE statement FROM @ddl;
    EXECUTE statement;
    DEALLOCATE PREPARE statement;
  END IF;
END$$
DELIMITER ;

CALL riskflow_v20260823_4_add_column_if_missing('config_release','deployment_stage','VARCHAR(32) NULL');
CALL riskflow_v20260823_4_add_column_if_missing('config_release','deployment_attempt_count','INT UNSIGNED NOT NULL DEFAULT 0');
CALL riskflow_v20260823_4_add_column_if_missing('config_release','max_deployment_attempts','INT UNSIGNED NOT NULL DEFAULT 3');
CALL riskflow_v20260823_4_add_column_if_missing('config_release','ack_timeout_seconds','INT UNSIGNED NOT NULL DEFAULT 60');
CALL riskflow_v20260823_4_add_column_if_missing('config_release','ack_deadline_at','DATETIME(6) NULL');
CALL riskflow_v20260823_4_add_column_if_missing('config_release','auto_rollback','TINYINT(1) NOT NULL DEFAULT 1');
CALL riskflow_v20260823_4_add_column_if_missing('config_release','rollback_of_release_id','CHAR(26) NULL');
CALL riskflow_v20260823_4_add_column_if_missing('config_release','rollback_release_id','CHAR(26) NULL');
CALL riskflow_v20260823_4_add_column_if_missing('config_release','failure_code','VARCHAR(64) NULL');
CALL riskflow_v20260823_4_add_column_if_missing('config_release','failure_message','VARCHAR(255) NULL');
DROP PROCEDURE riskflow_v20260823_4_add_column_if_missing;

SET @riskflow_release_deadline_index = (
  SELECT IF(COUNT(*) = 0,
            'CREATE INDEX idx_release_ack_deadline ON config_release (release_status, ack_deadline_at)',
            'SELECT 1')
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'config_release'
    AND index_name = 'idx_release_ack_deadline'
);
PREPARE riskflow_release_deadline_statement FROM @riskflow_release_deadline_index;
EXECUTE riskflow_release_deadline_statement;
DEALLOCATE PREPARE riskflow_release_deadline_statement;

INSERT INTO tenant_permission
    (permission_id, tenant_id, permission_code, resource_domain, action, effect, description)
SELECT CONCAT('prm_', SUBSTRING(SHA2(CONCAT(tenant.tenant_id, ':release.rollback'), 256), 1, 22)),
       tenant.tenant_id, 'release.rollback', 'release', 'rollback', 'ALLOW', '回滚运行时发布版本'
FROM tenant
WHERE tenant.row_status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1 FROM tenant_permission permission
      WHERE permission.tenant_id = tenant.tenant_id
        AND permission.permission_code = 'release.rollback'
        AND permission.effect = 'ALLOW'
  );

INSERT INTO tenant_role_permission (relation_id, tenant_id, role_id, permission_id)
SELECT CONCAT('rel_', SUBSTRING(SHA2(CONCAT(role_def.tenant_id, ':', role_def.role_id,
                                            ':release.rollback'), 256), 1, 22)),
       role_def.tenant_id, role_def.role_id, permission.permission_id
FROM tenant_role role_def
JOIN tenant_permission permission
  ON permission.tenant_id = role_def.tenant_id
 AND permission.permission_code = 'release.rollback'
 AND permission.effect = 'ALLOW'
 AND permission.row_status = 'ACTIVE'
WHERE role_def.row_status = 'ACTIVE'
  AND (role_def.is_system_role = 1 OR UPPER(role_def.role_code) IN ('OWNER', 'ADMIN', 'TENANT_OWNER'))
  AND NOT EXISTS (
      SELECT 1 FROM tenant_role_permission relation
      WHERE relation.tenant_id = role_def.tenant_id
        AND relation.role_id = role_def.role_id
        AND relation.permission_id = permission.permission_id
        AND relation.row_status = 'ACTIVE'
  );
