USE `riskflow_saas`;
CREATE TABLE IF NOT EXISTS `integration_connector` (
  `connector_id` CHAR(26) NOT NULL, `tenant_id` CHAR(26) NOT NULL, `workspace_id` CHAR(26) NOT NULL,
  `app_id` CHAR(26) NOT NULL, `environment_id` CHAR(26) NOT NULL, `connector_name` VARCHAR(128) NOT NULL,
  `connector_type` ENUM('KAFKA','MYSQL_CDC','OBJECT_STORAGE') NOT NULL,
  `direction` ENUM('SOURCE','SINK','BIDIRECTIONAL') NOT NULL DEFAULT 'SOURCE', `config_json` JSON NOT NULL,
  `secret_ref` VARCHAR(255) NOT NULL, `status` ENUM('DRAFT','READY','ERROR','DISABLED') NOT NULL DEFAULT 'DRAFT',
  `last_validation_status` VARCHAR(32) NOT NULL DEFAULT 'NOT_VALIDATED', `last_validated_at` DATETIME(6) DEFAULT NULL,
  `last_error_code` VARCHAR(64) DEFAULT NULL, `last_error_message` VARCHAR(255) DEFAULT NULL,
  `row_status` ENUM('ACTIVE','ARCHIVED','DELETED') NOT NULL DEFAULT 'ACTIVE', `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `created_by` CHAR(26) DEFAULT NULL, `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  `updated_by` CHAR(26) DEFAULT NULL, `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 1, `request_id` CHAR(64) DEFAULT NULL,
  `trace_id` CHAR(64) DEFAULT NULL, `source_request_id` CHAR(64) DEFAULT NULL, PRIMARY KEY (`connector_id`),
  UNIQUE KEY `uk_connector_scope_name` (`tenant_id`,`workspace_id`,`app_id`,`environment_id`,`connector_name`),
  INDEX `idx_connector_scope_status` (`tenant_id`,`app_id`,`environment_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='企业数据连接器配置';
