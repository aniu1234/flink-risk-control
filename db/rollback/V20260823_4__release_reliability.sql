-- Application rollback only: remove the new authorization grant.
-- Reliability columns remain expand-only so in-flight releases and the previous
-- application version remain readable during the rollback window.
DELETE relation
FROM tenant_role_permission relation
JOIN tenant_permission permission ON permission.permission_id = relation.permission_id
WHERE permission.permission_code = 'release.rollback'
  AND permission.permission_id = CONCAT(
      'prm_', SUBSTRING(SHA2(CONCAT(permission.tenant_id, ':release.rollback'), 256), 1, 22));

DELETE FROM tenant_permission
WHERE permission_code = 'release.rollback'
  AND permission_id = CONCAT('prm_', SUBSTRING(SHA2(CONCAT(tenant_id, ':release.rollback'), 256), 1, 22));
