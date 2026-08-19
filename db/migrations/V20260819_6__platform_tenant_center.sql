-- Platform tenant center authorization baseline.
INSERT INTO platform_role
    (platform_role_id, role_code, role_name, description, is_system_role, is_editable, status)
SELECT 'pro_platform_tenant_admin', 'PLATFORM_TENANT_ADMIN', '平台租户管理员',
       '管理平台租户目录、创建租户及执行生命周期操作', 1, 0, 'ACTIVE'
WHERE NOT EXISTS (
    SELECT 1 FROM platform_role WHERE role_code = 'PLATFORM_TENANT_ADMIN'
);

INSERT INTO platform_permission
    (platform_permission_id, permission_code, resource_domain, action, effect, description)
SELECT 'ppm_platform_tenant_read', 'platform.tenant.read', 'platform_tenant', 'read', 'ALLOW', '查看平台租户目录'
WHERE NOT EXISTS (SELECT 1 FROM platform_permission WHERE permission_code = 'platform.tenant.read');

INSERT INTO platform_permission
    (platform_permission_id, permission_code, resource_domain, action, effect, description)
SELECT 'ppm_platform_tenant_write', 'platform.tenant.write', 'platform_tenant', 'write', 'ALLOW', '创建和维护平台租户'
WHERE NOT EXISTS (SELECT 1 FROM platform_permission WHERE permission_code = 'platform.tenant.write');

INSERT INTO platform_permission
    (platform_permission_id, permission_code, resource_domain, action, effect, description)
SELECT 'ppm_platform_tenant_life', 'platform.tenant.lifecycle', 'platform_tenant', 'lifecycle', 'ALLOW', '执行租户生命周期操作'
WHERE NOT EXISTS (SELECT 1 FROM platform_permission WHERE permission_code = 'platform.tenant.lifecycle');

INSERT INTO platform_role_permission
    (platform_role_permission_id, platform_role_id, platform_permission_id)
SELECT 'prp_platform_tenant_read', role_def.platform_role_id, permission.platform_permission_id
FROM platform_role role_def
JOIN platform_permission permission ON permission.permission_code = 'platform.tenant.read'
WHERE role_def.role_code = 'PLATFORM_TENANT_ADMIN'
  AND NOT EXISTS (
      SELECT 1 FROM platform_role_permission relation
      WHERE relation.platform_role_id = role_def.platform_role_id
        AND relation.platform_permission_id = permission.platform_permission_id
  );

INSERT INTO platform_role_permission
    (platform_role_permission_id, platform_role_id, platform_permission_id)
SELECT 'prp_platform_tenant_write', role_def.platform_role_id, permission.platform_permission_id
FROM platform_role role_def
JOIN platform_permission permission ON permission.permission_code = 'platform.tenant.write'
WHERE role_def.role_code = 'PLATFORM_TENANT_ADMIN'
  AND NOT EXISTS (
      SELECT 1 FROM platform_role_permission relation
      WHERE relation.platform_role_id = role_def.platform_role_id
        AND relation.platform_permission_id = permission.platform_permission_id
  );

INSERT INTO platform_role_permission
    (platform_role_permission_id, platform_role_id, platform_permission_id)
SELECT 'prp_platform_tenant_life', role_def.platform_role_id, permission.platform_permission_id
FROM platform_role role_def
JOIN platform_permission permission ON permission.permission_code = 'platform.tenant.lifecycle'
WHERE role_def.role_code = 'PLATFORM_TENANT_ADMIN'
  AND NOT EXISTS (
      SELECT 1 FROM platform_role_permission relation
      WHERE relation.platform_role_id = role_def.platform_role_id
        AND relation.platform_permission_id = permission.platform_permission_id
  );
