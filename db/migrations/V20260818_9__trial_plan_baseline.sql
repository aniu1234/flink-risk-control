-- Forward migration: add the canonical B5-02 trial plan without changing existing subscriptions.
INSERT INTO `plan` (
  `plan_id`, `plan_code`, `plan_name`, `plan_version`, `billing_cycle`, `base_fee`, `currency`,
  `trial_days`, `included_decisions`, `included_events`, `max_qps_default`, `status`,
  `feature_flags_json`, `description`, `row_status`, `created_by`, `updated_by`, `row_version`
) VALUES (
  'pln_0000000000000000000001', 'trial', 'RiskFlow Trial', 'v1', 'TRIAL', 0.0000, 'CNY',
  14, 100000, 1000000, 100, 'ACTIVE',
  JSON_OBJECT('syncDecision', TRUE, 'streamingDecision', TRUE, 'productionAccess', FALSE),
  'Default trial entitlement baseline', 'ACTIVE', 'system', 'system', 1
) ON DUPLICATE KEY UPDATE
  `plan_name` = VALUES(`plan_name`),
  `trial_days` = VALUES(`trial_days`),
  `included_decisions` = VALUES(`included_decisions`),
  `included_events` = VALUES(`included_events`),
  `max_qps_default` = VALUES(`max_qps_default`),
  `feature_flags_json` = VALUES(`feature_flags_json`),
  `updated_at` = CURRENT_TIMESTAMP(6);
