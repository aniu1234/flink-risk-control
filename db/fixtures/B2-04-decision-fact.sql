-- B2-04 trusted-scope acceptance fixture.
-- Test data only. Do not load into production initialization.

INSERT INTO tenant (
  tenant_id, tenant_code, tenant_name, display_name, status
) VALUES (
  'tnt_0000000000000000000204', 'b204-tenant',
  'B2-04 Tenant', 'B2-04 Tenant', 'ACTIVE'
);

INSERT INTO workspace (
  workspace_id, tenant_id, workspace_code, workspace_name,
  is_default_workspace, status
) VALUES (
  'wks_0000000000000000000204', 'tnt_0000000000000000000204',
  'b204-workspace', 'B2-04 Workspace', 1, 'ACTIVE'
);

INSERT INTO application (
  app_id, tenant_id, workspace_id, app_code, app_name,
  app_type, timezone, status
) VALUES (
  'app_0000000000000000000204', 'tnt_0000000000000000000204',
  'wks_0000000000000000000204', 'b204-app', 'B2-04 App',
  'GENERAL', 'Asia/Shanghai', 'ONLINE'
);

INSERT INTO app_environment (
  environment_id, tenant_id, app_id, workspace_id, environment, status
) VALUES (
  'env_0000000000000000000204', 'tnt_0000000000000000000204',
  'app_0000000000000000000204', 'wks_0000000000000000000204',
  'TEST', 'ONLINE'
);

INSERT INTO api_credential (
  credential_id, tenant_id, app_id, environment_id, workspace_id,
  credential_name, key_id, credential_type, secret_hash, secret_version,
  rate_limit_per_minute, rate_limit_per_hour, scope_json,
  valid_from, valid_to, status, row_status
) VALUES (
  'crd_0000000000000000000204', 'tnt_0000000000000000000204',
  'app_0000000000000000000204', 'env_0000000000000000000204',
  'wks_0000000000000000000204', 'B2-04 acceptance credential',
  'rfk_b204_decision', 'API_KEY', SHA2('b2-04-decision-secret', 256), '1',
  120, 2000, '["decision.evaluate"]',
  DATE_SUB(NOW(3), INTERVAL 1 DAY), DATE_ADD(NOW(3), INTERVAL 30 DAY),
  'ACTIVE', 'ACTIVE'
);
