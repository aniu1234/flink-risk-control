-- Risk operations relations. Safe to execute after 00-riskflow-schema.sql.
CREATE TABLE IF NOT EXISTS `risk_case_decision_link` (
  `link_id` CHAR(26) NOT NULL COMMENT '案件决策关联ID',
  `tenant_id` CHAR(26) NOT NULL,
  `app_id` CHAR(26) NOT NULL,
  `environment_id` CHAR(26) NOT NULL,
  `case_id` CHAR(26) NOT NULL,
  `decision_id` CHAR(26) NOT NULL,
  `row_status` ENUM('ACTIVE','ARCHIVED','DELETED') NOT NULL DEFAULT 'ACTIVE',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `created_by` CHAR(26) DEFAULT NULL,
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  `updated_by` CHAR(26) DEFAULT NULL,
  `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 1,
  `request_id` CHAR(64) DEFAULT NULL,
  `trace_id` CHAR(64) DEFAULT NULL,
  PRIMARY KEY (`link_id`),
  UNIQUE KEY `uk_case_decision_link` (`tenant_id`, `case_id`, `decision_id`),
  INDEX `idx_decision_case_link` (`tenant_id`, `decision_id`, `case_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='案件与决策关联';

CREATE TABLE IF NOT EXISTS `risk_operation_tag` (
  `tag_id` CHAR(26) NOT NULL COMMENT '风险运营标签ID',
  `tenant_id` CHAR(26) NOT NULL,
  `app_id` CHAR(26) NOT NULL,
  `environment_id` CHAR(26) NOT NULL,
  `target_type` ENUM('DECISION','CASE') NOT NULL,
  `target_id` CHAR(26) NOT NULL,
  `tag_name` VARCHAR(64) NOT NULL,
  `operator_user_id` CHAR(26) DEFAULT NULL,
  `row_status` ENUM('ACTIVE','ARCHIVED','DELETED') NOT NULL DEFAULT 'ACTIVE',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `created_by` CHAR(26) DEFAULT NULL,
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  `updated_by` CHAR(26) DEFAULT NULL,
  `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 1,
  `request_id` CHAR(64) DEFAULT NULL,
  `trace_id` CHAR(64) DEFAULT NULL,
  PRIMARY KEY (`tag_id`),
  UNIQUE KEY `uk_risk_operation_tag` (`tenant_id`, `target_type`, `target_id`, `tag_name`),
  INDEX `idx_risk_tag_scope` (`tenant_id`, `app_id`, `environment_id`, `tag_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='决策与案件标签';
