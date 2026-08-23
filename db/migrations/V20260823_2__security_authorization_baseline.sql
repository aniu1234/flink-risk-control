-- P0 security baseline: tenant identity administration and platform entitlement governance.
INSERT INTO tenant_permission
    (permission_id, tenant_id, permission_code, resource_domain, action, effect, description)
SELECT CONCAT('prm_', SUBSTRING(SHA2(CONCAT(tenant.tenant_id, ':', definition.permission_code), 256), 1, 22)),
       tenant.tenant_id,
       definition.permission_code,
       definition.resource_domain,
       definition.action,
       'ALLOW',
       definition.description
FROM tenant
CROSS JOIN (
    SELECT 'identity.member.read' permission_code, 'identity.member' resource_domain, 'read' action,
           '查看租户成员' description
    UNION ALL SELECT 'identity.member.write', 'identity.member', 'write', '创建和维护租户成员'
    UNION ALL SELECT 'identity.member.activate', 'identity.member', 'activate', '激活租户成员'
    UNION ALL SELECT 'identity.member.invite', 'identity.member', 'invite', '邀请租户成员'
    UNION ALL SELECT 'identity.role.read', 'identity.role', 'read', '查看租户角色'
    UNION ALL SELECT 'identity.role.write', 'identity.role', 'write', '创建和维护租户角色'
    UNION ALL SELECT 'identity.role.assign', 'identity.role', 'assign', '分配租户角色'
    UNION ALL SELECT 'identity.permission.write', 'identity.permission', 'write', '创建租户权限'
    UNION ALL SELECT 'identity.session.revoke', 'identity.session', 'revoke', '吊销租户会话'
) definition
WHERE tenant.row_status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM tenant_permission permission
      WHERE permission.tenant_id = tenant.tenant_id
        AND permission.permission_code = definition.permission_code
        AND permission.effect = 'ALLOW'
  );

INSERT INTO tenant_role_permission
    (relation_id, tenant_id, role_id, permission_id)
SELECT CONCAT('rel_', SUBSTRING(SHA2(CONCAT(role_def.tenant_id, ':', role_def.role_id, ':',
                                            permission.permission_code), 256), 1, 22)),
       role_def.tenant_id,
       role_def.role_id,
       permission.permission_id
FROM tenant_role role_def
JOIN tenant_permission permission
  ON permission.tenant_id = role_def.tenant_id
 AND permission.permission_code IN (
     'identity.member.read',
     'identity.member.write',
     'identity.member.activate',
     'identity.member.invite',
     'identity.role.read',
     'identity.role.write',
     'identity.role.assign',
     'identity.permission.write',
     'identity.session.revoke'
 )
 AND permission.effect = 'ALLOW'
 AND permission.row_status = 'ACTIVE'
WHERE role_def.row_status = 'ACTIVE'
  AND (role_def.is_system_role = 1 OR UPPER(role_def.role_code) IN ('OWNER', 'ADMIN', 'TENANT_OWNER'))
  AND NOT EXISTS (
      SELECT 1
      FROM tenant_role_permission relation
      WHERE relation.tenant_id = role_def.tenant_id
        AND relation.role_id = role_def.role_id
        AND relation.permission_id = permission.permission_id
        AND relation.row_status = 'ACTIVE'
  );

INSERT INTO platform_permission
    (platform_permission_id, permission_code, resource_domain, action, effect, description)
SELECT 'ppm_entitlement_read', 'platform.entitlement.read', 'platform_entitlement', 'read', 'ALLOW',
       '查看平台套餐版本和租户权益覆盖'
WHERE NOT EXISTS (
    SELECT 1 FROM platform_permission WHERE permission_code = 'platform.entitlement.read'
);

INSERT INTO platform_permission
    (platform_permission_id, permission_code, resource_domain, action, effect, description)
SELECT 'ppm_entitlement_write', 'platform.entitlement.write', 'platform_entitlement', 'write', 'ALLOW',
       '创建平台套餐版本和租户权益覆盖'
WHERE NOT EXISTS (
    SELECT 1 FROM platform_permission WHERE permission_code = 'platform.entitlement.write'
);

INSERT INTO platform_role_permission
    (platform_role_permission_id, platform_role_id, platform_permission_id)
SELECT CONCAT('prp_', SUBSTRING(SHA2(CONCAT(role_def.platform_role_id, ':',
                                            permission.permission_code), 256), 1, 22)),
       role_def.platform_role_id,
       permission.platform_permission_id
FROM platform_role role_def
JOIN platform_permission permission
  ON permission.permission_code IN ('platform.entitlement.read', 'platform.entitlement.write')
WHERE role_def.role_code = 'PLATFORM_TENANT_ADMIN'
  AND role_def.row_status = 'ACTIVE'
  AND NOT EXISTS (
      SELECT 1
      FROM platform_role_permission relation
      WHERE relation.platform_role_id = role_def.platform_role_id
        AND relation.platform_permission_id = permission.platform_permission_id
        AND relation.row_status = 'ACTIVE'
  );

