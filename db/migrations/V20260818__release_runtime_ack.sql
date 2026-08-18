CREATE TABLE IF NOT EXISTS `runtime_snapshot_content` (
  `snapshot_id` CHAR(26) NOT NULL,
  `content_json` JSON NOT NULL,
  `content_sha256` CHAR(64) NOT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `created_by` CHAR(26) DEFAULT NULL,
  `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 1,
  PRIMARY KEY (`snapshot_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='运行时快照本地内容';

CREATE TABLE IF NOT EXISTS `release_runtime_ack` (
  `ack_id` CHAR(26) NOT NULL,
  `release_id` CHAR(26) NOT NULL,
  `tenant_id` CHAR(26) NOT NULL,
  `runtime_type` VARCHAR(32) NOT NULL,
  `instance_id` VARCHAR(128) NOT NULL,
  `stage` VARCHAR(32) NOT NULL,
  `status` VARCHAR(32) NOT NULL,
  `runtime_version` VARCHAR(128) DEFAULT NULL,
  `message` VARCHAR(512) DEFAULT NULL,
  `received_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `row_status` VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `created_by` CHAR(26) DEFAULT NULL,
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  `updated_by` CHAR(26) DEFAULT NULL,
  `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 1,
  `request_id` CHAR(64) DEFAULT NULL,
  `trace_id` CHAR(64) DEFAULT NULL,
  PRIMARY KEY (`ack_id`),
  UNIQUE KEY `uk_release_runtime_ack` (`release_id`, `runtime_type`, `instance_id`, `stage`),
  INDEX `idx_release_runtime_ack_status` (`release_id`, `stage`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='发布运行时回执';

ALTER TABLE `config_release` ADD COLUMN `rule_set_id` CHAR(26) DEFAULT NULL AFTER `environment_id`;

CREATE TABLE IF NOT EXISTS `outbox_event` (
  `outbox_id` CHAR(26) NOT NULL,
  `tenant_id` CHAR(26) DEFAULT NULL,
  `app_id` CHAR(26) DEFAULT NULL,
  `environment_id` CHAR(26) DEFAULT NULL,
  `aggregate_type` VARCHAR(64) NOT NULL,
  `aggregate_id` CHAR(26) NOT NULL,
  `event_type` VARCHAR(128) NOT NULL,
  `event_key` VARCHAR(255) NOT NULL,
  `payload_json` JSON NOT NULL,
  `status` VARCHAR(32) NOT NULL DEFAULT 'PENDING',
  `available_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `published_at` DATETIME(6) DEFAULT NULL,
  `retry_count` INT UNSIGNED NOT NULL DEFAULT 0,
  `last_error` VARCHAR(512) DEFAULT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `created_by` CHAR(26) DEFAULT NULL,
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  `updated_by` CHAR(26) DEFAULT NULL,
  `row_version` BIGINT UNSIGNED NOT NULL DEFAULT 1,
  `request_id` CHAR(64) DEFAULT NULL,
  `trace_id` CHAR(64) DEFAULT NULL,
  PRIMARY KEY (`outbox_id`),
  UNIQUE KEY `uk_outbox_event_key` (`event_key`),
  INDEX `idx_outbox_pending` (`status`, `available_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='事务事件发件箱';
