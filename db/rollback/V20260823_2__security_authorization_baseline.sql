-- Roll back the P0 security authorization baseline.
DELETE relation
FROM platform_role_permission relation
JOIN platform_permission permission
  ON permission.platform_permission_id = relation.platform_permission_id
WHERE permission.permission_code IN ('platform.entitlement.read', 'platform.entitlement.write');

DELETE FROM platform_permission
WHERE permission_code IN ('platform.entitlement.read', 'platform.entitlement.write');

DELETE relation
FROM tenant_role_permission relation
JOIN tenant_permission permission
  ON permission.permission_id = relation.permission_id
 AND permission.tenant_id = relation.tenant_id
WHERE permission.permission_code IN (
    'identity.member.read',
    'identity.member.write',
    'identity.member.activate',
    'identity.member.invite',
    'identity.role.read',
    'identity.role.write',
    'identity.role.assign',
    'identity.permission.write',
    'identity.session.revoke'
);

DELETE FROM tenant_permission
WHERE permission_code IN (
    'identity.member.read',
    'identity.member.write',
    'identity.member.activate',
    'identity.member.invite',
    'identity.role.read',
    'identity.role.write',
    'identity.role.assign',
    'identity.permission.write',
    'identity.session.revoke'
);

