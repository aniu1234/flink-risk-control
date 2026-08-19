ALTER TABLE `onboarding_task`
  MODIFY COLUMN `task_type` ENUM('TRIAL_SETUP','PRODUCTION_ONLINE','SECURITY_HARDEN','COMPLIANCE_AUDIT','TENANT_LIFECYCLE')
  NOT NULL DEFAULT 'TRIAL_SETUP';

ALTER TABLE `onboarding_progress`
  MODIFY COLUMN `task_type` ENUM('TRIAL_SETUP','PRODUCTION_ONLINE','SECURITY_HARDEN','COMPLIANCE_AUDIT','TENANT_LIFECYCLE')
  NOT NULL DEFAULT 'TRIAL_SETUP';

ALTER TABLE `api_credential`
  MODIFY COLUMN `status` ENUM('ACTIVE','ROTATING','EXPIRED','REVOKED','SUSPENDED')
  NOT NULL DEFAULT 'ACTIVE';

CREATE TABLE IF NOT EXISTS `tenant_lifecycle_resource_snapshot` (
  `task_id` CHAR(26) NOT NULL,
  `tenant_id` CHAR(26) NOT NULL,
  `resource_type` ENUM('TENANT','ENVIRONMENT','CREDENTIAL') NOT NULL,
  `resource_id` CHAR(26) NOT NULL,
  `previous_status` VARCHAR(32) NOT NULL,
  `previous_flag` TINYINT(1) DEFAULT NULL,
  `restored_at` DATETIME(6) DEFAULT NULL,
  `row_status` ENUM('ACTIVE','ARCHIVED','DELETED') NOT NULL DEFAULT 'ACTIVE',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `created_by` CHAR(26) DEFAULT NULL,
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  `updated_by` CHAR(26) DEFAULT NULL,
  `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 1,
  `request_id` VARCHAR(64) DEFAULT NULL,
  `trace_id` VARCHAR(64) DEFAULT NULL,
  PRIMARY KEY (`task_id`, `resource_type`, `resource_id`),
  INDEX `idx_lifecycle_snapshot_tenant_restore` (`tenant_id`, `restored_at`, `resource_type`),
  INDEX `idx_lifecycle_snapshot_resource` (`tenant_id`, `resource_type`, `resource_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='租户生命周期资源快照';
