-- Align the historical full SaaS schema with current control-plane persistence names.
-- Safe for existing data: old compatibility columns are retained and backfilled.
DROP PROCEDURE IF EXISTS riskflow_add_column_if_missing;
DELIMITER $$
CREATE PROCEDURE riskflow_add_column_if_missing(IN p_table VARCHAR(64), IN p_column VARCHAR(64), IN p_definition VARCHAR(512))
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = p_table AND column_name = p_column) THEN
    SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_definition);
    PREPARE statement FROM @ddl; EXECUTE statement; DEALLOCATE PREPARE statement;
  END IF;
END$$
DELIMITER ;

CALL riskflow_add_column_if_missing('config_release','rule_set_id','CHAR(26) NULL AFTER `environment_id`');
CALL riskflow_add_column_if_missing('config_release','source_runtime_snapshot_id','CHAR(26) NULL');
CALL riskflow_add_column_if_missing('config_release','target_runtime_snapshot_id','CHAR(26) NULL');
CALL riskflow_add_column_if_missing('config_release','expected_impact_tenant_app_envs','JSON NULL');
CALL riskflow_add_column_if_missing('config_release','release_note','VARCHAR(255) NULL');
CALL riskflow_add_column_if_missing('runtime_snapshot','workspace_id','CHAR(26) NULL AFTER `tenant_id`');

UPDATE config_release SET source_runtime_snapshot_id = source_snapshot_id WHERE source_runtime_snapshot_id IS NULL AND source_snapshot_id IS NOT NULL;
UPDATE config_release SET target_runtime_snapshot_id = target_snapshot_id WHERE target_runtime_snapshot_id IS NULL AND target_snapshot_id IS NOT NULL;
UPDATE config_release SET expected_impact_tenant_app_envs = expected_impact_scope_json WHERE expected_impact_tenant_app_envs IS NULL AND expected_impact_scope_json IS NOT NULL;
UPDATE runtime_snapshot s JOIN config_release r ON r.release_id=s.release_id SET s.workspace_id=r.workspace_id WHERE s.workspace_id IS NULL;
DROP PROCEDURE riskflow_add_column_if_missing;
