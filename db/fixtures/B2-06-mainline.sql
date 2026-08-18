-- B2-06 tenant A trusted-scope acceptance fixture.
-- Test data only. Do not load into production initialization.

INSERT INTO tenant (
  tenant_id, tenant_code, tenant_name, display_name, status
) VALUES (
  'tnt_0000000000000000000206', 'b206a-tenant',
  'B2-06 tenant A Tenant', 'B2-06 tenant A Tenant', 'ACTIVE'
);

INSERT INTO workspace (
  workspace_id, tenant_id, workspace_code, workspace_name,
  is_default_workspace, status
) VALUES (
  'wks_0000000000000000000206', 'tnt_0000000000000000000206',
  'b206a-workspace', 'B2-06 tenant A Workspace', 1, 'ACTIVE'
);

INSERT INTO application (
  app_id, tenant_id, workspace_id, app_code, app_name,
  app_type, timezone, status
) VALUES (
  'app_0000000000000000000206', 'tnt_0000000000000000000206',
  'wks_0000000000000000000206', 'b206a-app', 'B2-06 tenant A App',
  'GENERAL', 'Asia/Shanghai', 'ONLINE'
);

INSERT INTO app_environment (
  environment_id, tenant_id, app_id, workspace_id, environment, status
) VALUES (
  'env_0000000000000000000206', 'tnt_0000000000000000000206',
  'app_0000000000000000000206', 'wks_0000000000000000000206',
  'TEST', 'ONLINE'
);

INSERT INTO api_credential (
  credential_id, tenant_id, app_id, environment_id, workspace_id,
  credential_name, key_id, credential_type, secret_hash, secret_version,
  rate_limit_per_minute, rate_limit_per_hour, scope_json,
  valid_from, valid_to, status, row_status
) VALUES (
  'crd_0000000000000000000206', 'tnt_0000000000000000000206',
  'app_0000000000000000000206', 'env_0000000000000000000206',
  'wks_0000000000000000000206', 'B2-06 tenant A acceptance credential',
  'rfk_b206a_decision', 'API_KEY', SHA2('b2-06-tenant-a-secret', 256), '1',
  120, 2000, '["decision.evaluate"]',
  DATE_SUB(NOW(3), INTERVAL 1 DAY), DATE_ADD(NOW(3), INTERVAL 30 DAY),
  'ACTIVE', 'ACTIVE'
);

-- B2-06 tenant B trusted-scope acceptance fixture.
-- Test data only. Do not load into production initialization.

INSERT INTO tenant (
  tenant_id, tenant_code, tenant_name, display_name, status
) VALUES (
  'tnt_0000000000000000001206', 'b206b-tenant',
  'B2-06 tenant B Tenant', 'B2-06 tenant B Tenant', 'ACTIVE'
);

INSERT INTO workspace (
  workspace_id, tenant_id, workspace_code, workspace_name,
  is_default_workspace, status
) VALUES (
  'wks_0000000000000000001206', 'tnt_0000000000000000001206',
  'b206b-workspace', 'B2-06 tenant B Workspace', 1, 'ACTIVE'
);

INSERT INTO application (
  app_id, tenant_id, workspace_id, app_code, app_name,
  app_type, timezone, status
) VALUES (
  'app_0000000000000000001206', 'tnt_0000000000000000001206',
  'wks_0000000000000000001206', 'b206b-app', 'B2-06 tenant B App',
  'GENERAL', 'Asia/Shanghai', 'ONLINE'
);

INSERT INTO app_environment (
  environment_id, tenant_id, app_id, workspace_id, environment, status
) VALUES (
  'env_0000000000000000001206', 'tnt_0000000000000000001206',
  'app_0000000000000000001206', 'wks_0000000000000000001206',
  'TEST', 'ONLINE'
);

INSERT INTO api_credential (
  credential_id, tenant_id, app_id, environment_id, workspace_id,
  credential_name, key_id, credential_type, secret_hash, secret_version,
  rate_limit_per_minute, rate_limit_per_hour, scope_json,
  valid_from, valid_to, status, row_status
) VALUES (
  'crd_0000000000000000001206', 'tnt_0000000000000000001206',
  'app_0000000000000000001206', 'env_0000000000000000001206',
  'wks_0000000000000000001206', 'B2-06 tenant B acceptance credential',
  'rfk_b206b_decision', 'API_KEY', SHA2('b2-06-tenant-b-secret', 256), '1',
  120, 2000, '["decision.evaluate"]',
  DATE_SUB(NOW(3), INTERVAL 1 DAY), DATE_ADD(NOW(3), INTERVAL 30 DAY),
  'ACTIVE', 'ACTIVE'
);
