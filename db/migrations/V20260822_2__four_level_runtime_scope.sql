UPDATE runtime_snapshot snapshot
JOIN config_release release_record ON release_record.release_id = snapshot.release_id
SET snapshot.workspace_id = release_record.workspace_id
WHERE snapshot.workspace_id IS NULL;

ALTER TABLE runtime_snapshot
  MODIFY COLUMN workspace_id CHAR(26) NOT NULL,
  DROP INDEX uk_snapshot_version_scope,
  DROP INDEX idx_snapshot_status,
  DROP INDEX idx_runtime_snapshot_scope_version,
  ADD UNIQUE KEY uk_snapshot_version_scope
    (tenant_id, workspace_id, app_id, environment_id, snapshot_version),
  ADD INDEX idx_snapshot_status
    (tenant_id, workspace_id, app_id, environment_id, snapshot_status, created_at);

ALTER TABLE rule_set
  DROP INDEX uk_rule_set_code_scope,
  ADD UNIQUE KEY uk_rule_set_code_scope
    (tenant_id, workspace_id, app_id, environment_id, rule_set_code);

ALTER TABLE rule_definition
  DROP INDEX uk_rule_code_scope,
  ADD UNIQUE KEY uk_rule_code_scope
    (tenant_id, workspace_id, app_id, environment_id, rule_set_id, rule_code);

ALTER TABLE tenant_runtime_profile
  DROP INDEX uk_runtime_profile_scope_version,
  ADD UNIQUE KEY uk_runtime_profile_scope_version
    (tenant_id, workspace_id, app_id, environment_id, profile_version);
