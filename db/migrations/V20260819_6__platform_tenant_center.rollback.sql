DELETE relation FROM platform_role_permission relation
JOIN platform_role role_def ON role_def.platform_role_id = relation.platform_role_id
JOIN platform_permission permission ON permission.platform_permission_id = relation.platform_permission_id
WHERE role_def.role_code = 'PLATFORM_TENANT_ADMIN'
  AND permission.permission_code IN ('platform.tenant.read', 'platform.tenant.write', 'platform.tenant.lifecycle');

DELETE FROM platform_permission
WHERE permission_code IN ('platform.tenant.read', 'platform.tenant.write', 'platform.tenant.lifecycle');

DELETE FROM platform_role WHERE role_code = 'PLATFORM_TENANT_ADMIN';
