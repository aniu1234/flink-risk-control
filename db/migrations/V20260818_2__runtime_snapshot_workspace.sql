ALTER TABLE runtime_snapshot
    ADD COLUMN workspace_id CHAR(26) NULL AFTER tenant_id;

CREATE INDEX idx_runtime_snapshot_scope_version
    ON runtime_snapshot (tenant_id, workspace_id, app_id, environment_id, snapshot_version);
