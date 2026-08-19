ALTER TABLE `security_event`
  MODIFY COLUMN `event_type` ENUM(
    'LOGIN_FAIL','KEY_ABUSE','IP_ANOMALY','PERMISSION_ESCALATION','DDoS_ATTACK','DATA_EXPORT','ACCOUNT_RECOVERY'
  ) NOT NULL;

CREATE TABLE IF NOT EXISTS `account_recovery_code` (
  `recovery_code_id` CHAR(26) NOT NULL COMMENT '恢复码ID',
  `user_id` CHAR(26) NOT NULL COMMENT '平台用户ID',
  `code_hash` CHAR(43) NOT NULL COMMENT 'SHA-256 Base64URL摘要',
  `expires_at` DATETIME(6) NOT NULL,
  `consumed_at` DATETIME(6) DEFAULT NULL,
  `row_status` ENUM('ACTIVE','ARCHIVED','DELETED') NOT NULL DEFAULT 'ACTIVE',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `created_by` CHAR(26) DEFAULT NULL,
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  `updated_by` CHAR(26) DEFAULT NULL,
  `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 1,
  `request_id` VARCHAR(64) DEFAULT NULL,
  `trace_id` VARCHAR(64) DEFAULT NULL,
  PRIMARY KEY (`recovery_code_id`),
  UNIQUE KEY `uk_account_recovery_code_hash` (`code_hash`),
  INDEX `idx_account_recovery_user` (`user_id`, `row_status`, `expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='账户离线一次性恢复码';
