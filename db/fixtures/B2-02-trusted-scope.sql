-- B2-02 trusted-scope acceptance fixture.
-- Test data only. Do not load into production initialization.

INSERT INTO tenant (
  tenant_id, tenant_code, tenant_name, display_name, status
) VALUES (
  'tnt_0000000000000000000202', 'b202-tenant',
  'B2-02 Tenant', 'B2-02 Tenant', 'ACTIVE'
);

INSERT INTO workspace (
  workspace_id, tenant_id, workspace_code, workspace_name,
  is_default_workspace, status
) VALUES (
  'wks_0000000000000000000202', 'tnt_0000000000000000000202',
  'b202-workspace', 'B2-02 Workspace', 1, 'ACTIVE'
);

INSERT INTO application (
  app_id, tenant_id, workspace_id, app_code, app_name,
  app_type, timezone, status
) VALUES (
  'app_0000000000000000000202', 'tnt_0000000000000000000202',
  'wks_0000000000000000000202', 'b202-app', 'B2-02 App',
  'GENERAL', 'Asia/Shanghai', 'ONLINE'
);

INSERT INTO app_environment (
  environment_id, tenant_id, app_id, workspace_id, environment, status
) VALUES (
  'env_0000000000000000000202', 'tnt_0000000000000000000202',
  'app_0000000000000000000202', 'wks_0000000000000000000202',
  'TEST', 'ONLINE'
);

INSERT INTO api_credential (
  credential_id, tenant_id, app_id, environment_id, workspace_id,
  credential_name, key_id, credential_type, secret_hash, secret_version,
  rate_limit_per_minute, rate_limit_per_hour, scope_json,
  valid_from, valid_to, status, row_status
) VALUES (
  'crd_0000000000000000000202', 'tnt_0000000000000000000202',
  'app_0000000000000000000202', 'env_0000000000000000000202',
  'wks_0000000000000000000202', 'B2-02 acceptance credential',
  'rfk_b202_key', 'API_KEY', SHA2('b2-02-client-secret', 256), '1',
  120, 2000, '["decision.evaluate"]',
  DATE_SUB(NOW(3), INTERVAL 1 DAY), DATE_ADD(NOW(3), INTERVAL 30 DAY),
  'ACTIVE', 'ACTIVE'
);
