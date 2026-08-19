DELETE rp FROM `tenant_role_permission` rp
JOIN `tenant_permission` p ON p.`permission_id` = rp.`permission_id`
WHERE p.`permission_code` IN ('billing.subscription.read', 'billing.subscription.write');
DELETE FROM `tenant_permission` WHERE `permission_code` IN ('billing.subscription.read', 'billing.subscription.write');
DELETE FROM `plan_version` WHERE `plan_version_id` = 'plv_0000000000000000000001';
DELETE FROM `entitlement` WHERE `entitlement_id` IN ('ent_0000000000000000000001', 'ent_0000000000000000000002');
