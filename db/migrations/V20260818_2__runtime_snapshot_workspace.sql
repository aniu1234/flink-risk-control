-- Re-runnable workspace scope expansion for existing runtime snapshots.
DROP PROCEDURE IF EXISTS riskflow_v20260818_2_align_workspace;
DELIMITER $$
CREATE PROCEDURE riskflow_v20260818_2_align_workspace()
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'runtime_snapshot'
      AND column_name = 'workspace_id'
  ) THEN
    ALTER TABLE runtime_snapshot
      ADD COLUMN workspace_id CHAR(26) NULL AFTER tenant_id;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'runtime_snapshot'
      AND index_name = 'idx_runtime_snapshot_scope_version'
  ) THEN
    CREATE INDEX idx_runtime_snapshot_scope_version
      ON runtime_snapshot (tenant_id, workspace_id, app_id, environment_id, snapshot_version);
  END IF;
END$$
DELIMITER ;

CALL riskflow_v20260818_2_align_workspace();
DROP PROCEDURE riskflow_v20260818_2_align_workspace;
