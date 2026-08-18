-- New-database initialization only. Existing databases must use db/migrations.
CREATE TABLE IF NOT EXISTS runtime_snapshot_content (
  snapshot_id CHAR(26) NOT NULL, content_json JSON NOT NULL, content_sha256 CHAR(64) NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), created_by CHAR(26) NULL,
  row_version BIGINT UNSIGNED NOT NULL DEFAULT 1, PRIMARY KEY (snapshot_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS release_runtime_ack (
  ack_id CHAR(26) NOT NULL, release_id CHAR(26) NOT NULL, tenant_id CHAR(26) NOT NULL,
  runtime_type VARCHAR(32) NOT NULL, instance_id VARCHAR(128) NOT NULL, stage VARCHAR(32) NOT NULL,
  status VARCHAR(32) NOT NULL, runtime_version VARCHAR(128) NULL, message VARCHAR(512) NULL,
  received_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), row_status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), created_by CHAR(26) NULL,
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6), updated_by CHAR(26) NULL,
  row_version BIGINT UNSIGNED NOT NULL DEFAULT 1, request_id CHAR(64) NULL, trace_id CHAR(64) NULL,
  PRIMARY KEY (ack_id), UNIQUE KEY uk_release_runtime_ack (release_id,runtime_type,instance_id,stage),
  INDEX idx_release_runtime_ack_status (release_id,stage,status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
