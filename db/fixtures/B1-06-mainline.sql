INSERT INTO tenant (tenant_id, tenant_code, tenant_name, display_name, status)
VALUES
  ('tnt_0000000000000000000001', 'b106_a', 'B1 Tenant A', 'B1 Tenant A', 'ACTIVE'),
  ('tnt_0000000000000000000002', 'b106_b', 'B1 Tenant B', 'B1 Tenant B', 'ACTIVE')
ON DUPLICATE KEY UPDATE tenant_name = VALUES(tenant_name), status = 'ACTIVE';

INSERT INTO workspace (workspace_id, tenant_id, workspace_code, workspace_name, is_default_workspace)
VALUES
  ('wks_0000000000000000000001', 'tnt_0000000000000000000001', 'main', 'Tenant A Main', 1),
  ('wks_0000000000000000000002', 'tnt_0000000000000000000002', 'main', 'Tenant B Main', 1)
ON DUPLICATE KEY UPDATE workspace_name = VALUES(workspace_name), status = 'ACTIVE';

INSERT INTO application (app_id, tenant_id, workspace_id, app_code, app_name, status)
VALUES
  ('app_0000000000000000000001', 'tnt_0000000000000000000001', 'wks_0000000000000000000001', 'risk', 'Tenant A Risk', 'ONLINE'),
  ('app_0000000000000000000002', 'tnt_0000000000000000000002', 'wks_0000000000000000000002', 'risk', 'Tenant B Risk', 'ONLINE')
ON DUPLICATE KEY UPDATE app_name = VALUES(app_name), status = 'ONLINE';

INSERT INTO app_environment (environment_id, tenant_id, app_id, workspace_id, environment, status)
VALUES
  ('env_0000000000000000000001', 'tnt_0000000000000000000001', 'app_0000000000000000000001', 'wks_0000000000000000000001', 'prod', 'ONLINE'),
  ('env_0000000000000000000002', 'tnt_0000000000000000000002', 'app_0000000000000000000002', 'wks_0000000000000000000002', 'prod', 'ONLINE')
ON DUPLICATE KEY UPDATE status = 'ONLINE';

INSERT INTO platform_user (user_id, email, display_name, status, identity_provider, provider_subject)
VALUES ('usr_0000000000000000000001', 'b1-mainline@riskflow.test', 'B1 Mainline', 'ACTIVE', 'oidc', 'b1-mainline-user')
ON DUPLICATE KEY UPDATE status = 'ACTIVE', provider_subject = VALUES(provider_subject);

INSERT INTO tenant_member (member_id, tenant_id, user_id, workspace_id, member_name, member_email,
                           member_type, status, identity_provider, provider_subject)
VALUES ('mem_0000000000000000000001', 'tnt_0000000000000000000001', 'usr_0000000000000000000001',
        'wks_0000000000000000000001', 'B1 Mainline', 'b1-mainline@riskflow.test',
        'HUMAN', 'ACTIVE', 'oidc', 'b1-mainline-user')
ON DUPLICATE KEY UPDATE status = 'ACTIVE', provider_subject = VALUES(provider_subject);

INSERT INTO tenant_role (role_id, tenant_id, role_code, name, scope_type, status)
VALUES ('rol_0000000000000000000001', 'tnt_0000000000000000000001', 'b1-console', 'B1 Console', 'APP', 'ACTIVE')
ON DUPLICATE KEY UPDATE status = 'ACTIVE';

INSERT INTO tenant_permission (permission_id, tenant_id, permission_code, resource_domain, action, effect)
VALUES
  ('prm_0000000000000000000001', 'tnt_0000000000000000000001', 'strategy.rule_set.read', 'strategy', 'read', 'ALLOW'),
  ('prm_0000000000000000000002', 'tnt_0000000000000000000001', 'release.read', 'release', 'read', 'ALLOW'),
  ('prm_0000000000000000000003', 'tnt_0000000000000000000001', 'release.read', 'release', 'read', 'DENY'),
  ('prm_0000000000000000000004', 'tnt_0000000000000000000001', 'billing.subscription.read', 'billing.subscription', 'read', 'ALLOW'),
  ('prm_0000000000000000000005', 'tnt_0000000000000000000001', 'billing.subscription.write', 'billing.subscription', 'write', 'ALLOW')
ON DUPLICATE KEY UPDATE row_status = 'ACTIVE';

INSERT INTO tenant_role_permission (relation_id, tenant_id, role_id, permission_id)
VALUES
  ('rel_0000000000000000000001', 'tnt_0000000000000000000001', 'rol_0000000000000000000001', 'prm_0000000000000000000001'),
  ('rel_0000000000000000000002', 'tnt_0000000000000000000001', 'rol_0000000000000000000001', 'prm_0000000000000000000002'),
  ('rel_0000000000000000000003', 'tnt_0000000000000000000001', 'rol_0000000000000000000001', 'prm_0000000000000000000003'),
  ('rel_0000000000000000000004', 'tnt_0000000000000000000001', 'rol_0000000000000000000001', 'prm_0000000000000000000004'),
  ('rel_0000000000000000000005', 'tnt_0000000000000000000001', 'rol_0000000000000000000001', 'prm_0000000000000000000005')
ON DUPLICATE KEY UPDATE row_status = 'ACTIVE';

INSERT INTO tenant_member_role (member_role_id, tenant_id, member_id, role_id, workspace_id, app_id,
                                environment_id, status)
VALUES ('mrl_0000000000000000000001', 'tnt_0000000000000000000001', 'mem_0000000000000000000001',
        'rol_0000000000000000000001', 'wks_0000000000000000000001', 'app_0000000000000000000001',
        'env_0000000000000000000001', 'ACTIVE')
ON DUPLICATE KEY UPDATE status = 'ACTIVE', row_status = 'ACTIVE';
