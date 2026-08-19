-- Local-only fixture: bind the B1 mainline user to the platform tenant administrator role.
INSERT INTO platform_user_role
    (platform_user_role_id, user_id, platform_role_id, membership_scope, is_default, status)
SELECT 'pur_local_platform_admin', 'usr_0000000000000000000001', role_def.platform_role_id,
       'GLOBAL', 1, 'ACTIVE'
FROM platform_role role_def
WHERE role_def.role_code = 'PLATFORM_TENANT_ADMIN'
  AND NOT EXISTS (
      SELECT 1 FROM platform_user_role relation
      WHERE relation.user_id = 'usr_0000000000000000000001'
        AND relation.platform_role_id = role_def.platform_role_id
        AND relation.membership_scope = 'GLOBAL'
  );
