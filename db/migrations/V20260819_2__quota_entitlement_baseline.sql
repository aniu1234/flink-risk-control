-- P0-QUOTA: canonical quota entitlement definitions and trial plan version.
INSERT INTO `entitlement` (`entitlement_id`, `entitlement_code`, `entitlement_name`, `entitlement_type`,
  `metric_code`, `unit`, `value_type`, `apply_scope`, `default_limit`, `soft_limit_ratio`,
  `is_toggle`, `is_billable`, `status`, `category`, `row_status`, `created_by`, `updated_by`, `row_version`)
VALUES
  ('ent_0000000000000000000001', 'quota.decision.sync.monthly', '同步决策月配额', 'QUOTA',
   'decision.sync.request', 'COUNT', 'INTEGER', 'TENANT', 100000, 0.8500, 0, 1, 'ACTIVE', 'DECISION', 'ACTIVE', 'system', 'system', 1),
  ('ent_0000000000000000000002', 'quota.event.ingested.monthly', '事件接收月配额', 'QUOTA',
   'event.ingested', 'COUNT', 'INTEGER', 'TENANT', 1000000, 0.8500, 0, 1, 'ACTIVE', 'INGESTION', 'ACTIVE', 'system', 'system', 1)
ON DUPLICATE KEY UPDATE `entitlement_name` = VALUES(`entitlement_name`), `metric_code` = VALUES(`metric_code`),
  `default_limit` = VALUES(`default_limit`), `soft_limit_ratio` = VALUES(`soft_limit_ratio`), `updated_at` = CURRENT_TIMESTAMP(6);

INSERT INTO `plan_version` (`plan_version_id`, `plan_id`, `plan_version`, `version_name`, `status`, `is_default`,
  `effective_from`, `included_decisions`, `included_events`, `max_qps`, `quota_policy_json`, `feature_flags_json`,
  `approval_status`, `approved_at`, `approved_by`, `version_reason`, `row_status`, `created_by`, `updated_by`, `row_version`)
SELECT 'plv_0000000000000000000001', `plan_id`, 'v1', 'Trial v1', 'ACTIVE', 1, CURRENT_TIMESTAMP(6),
  `included_decisions`, `included_events`, `max_qps_default`, JSON_OBJECT('decision.sync.request', 'HARD'),
  `feature_flags_json`, 'AUTO', CURRENT_TIMESTAMP(6), 'system', 'P0 quota baseline', 'ACTIVE', 'system', 'system', 1
FROM `plan` WHERE `plan_code` = 'trial' AND `plan_version` = 'v1' AND `row_status` = 'ACTIVE'
ON DUPLICATE KEY UPDATE `included_decisions` = VALUES(`included_decisions`), `included_events` = VALUES(`included_events`),
  `max_qps` = VALUES(`max_qps`), `quota_policy_json` = VALUES(`quota_policy_json`), `updated_at` = CURRENT_TIMESTAMP(6);

INSERT INTO `tenant_permission` (`permission_id`, `tenant_id`, `permission_code`, `resource_domain`, `action`,
  `effect`, `description`, `row_status`, `created_by`, `updated_by`, `row_version`)
SELECT CONCAT('prm_', SUBSTRING(SHA2(CONCAT(`tenant_id`, ':billing.subscription.read'), 256), 1, 22)),
  `tenant_id`, 'billing.subscription.read', 'billing.subscription', 'read', 'ALLOW',
  'Read plans, subscriptions and effective quotas', 'ACTIVE', 'system', 'system', 1
FROM `tenant` WHERE `row_status` = 'ACTIVE'
ON DUPLICATE KEY UPDATE `row_status` = 'ACTIVE', `description` = VALUES(`description`), `updated_at` = CURRENT_TIMESTAMP(6);

INSERT INTO `tenant_permission` (`permission_id`, `tenant_id`, `permission_code`, `resource_domain`, `action`,
  `effect`, `description`, `row_status`, `created_by`, `updated_by`, `row_version`)
SELECT CONCAT('prm_', SUBSTRING(SHA2(CONCAT(`tenant_id`, ':billing.subscription.write'), 256), 1, 22)),
  `tenant_id`, 'billing.subscription.write', 'billing.subscription', 'write', 'ALLOW',
  'Manage plan versions and tenant entitlement overrides', 'ACTIVE', 'system', 'system', 1
FROM `tenant` WHERE `row_status` = 'ACTIVE'
ON DUPLICATE KEY UPDATE `row_status` = 'ACTIVE', `description` = VALUES(`description`), `updated_at` = CURRENT_TIMESTAMP(6);

INSERT INTO `tenant_role_permission` (`relation_id`, `tenant_id`, `role_id`, `permission_id`, `granted_by`,
  `row_status`, `created_by`, `updated_by`, `row_version`)
SELECT CONCAT('rel_', SUBSTRING(SHA2(CONCAT(r.`tenant_id`, ':', r.`role_id`, ':', p.`permission_code`), 256), 1, 22)),
  r.`tenant_id`, r.`role_id`, p.`permission_id`, 'system', 'ACTIVE', 'system', 'system', 1
FROM `tenant_role` r
JOIN `tenant_permission` p ON p.`tenant_id` = r.`tenant_id`
  AND p.`permission_code` IN ('billing.subscription.read', 'billing.subscription.write')
  AND p.`effect` = 'ALLOW' AND p.`row_status` = 'ACTIVE'
WHERE r.`row_status` = 'ACTIVE' AND r.`status` = 'ACTIVE'
  AND (r.`is_system_role` = 1 OR UPPER(r.`role_code`) IN ('OWNER', 'ADMIN', 'TENANT_OWNER'))
ON DUPLICATE KEY UPDATE `row_status` = 'ACTIVE', `updated_at` = CURRENT_TIMESTAMP(6);
