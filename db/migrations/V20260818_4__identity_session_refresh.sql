-- B1-01: add tenant-scoped refresh-token rotation to the active identity_session model.
-- Existing sessions remain valid for access-token use but cannot refresh until reissued.

DROP PROCEDURE IF EXISTS riskflow_add_identity_session_refresh;
DELIMITER $$
CREATE PROCEDURE riskflow_add_identity_session_refresh()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'identity_session' AND column_name = 'workspace_id') THEN
    ALTER TABLE identity_session ADD COLUMN workspace_id CHAR(26) DEFAULT NULL COMMENT '当前工作空间ID' AFTER membership_id;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'identity_session' AND column_name = 'app_id') THEN
    ALTER TABLE identity_session ADD COLUMN app_id CHAR(26) DEFAULT NULL COMMENT '当前应用ID' AFTER workspace_id;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'identity_session' AND column_name = 'environment_id') THEN
    ALTER TABLE identity_session ADD COLUMN environment_id VARCHAR(32) DEFAULT NULL COMMENT '当前环境ID' AFTER app_id;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'identity_session' AND column_name = 'refresh_token_hash') THEN
    ALTER TABLE identity_session ADD COLUMN refresh_token_hash CHAR(64) DEFAULT NULL COMMENT 'Refresh Token SHA-256' AFTER session_token_jti;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'identity_session' AND column_name = 'refresh_expires_at') THEN
    ALTER TABLE identity_session ADD COLUMN refresh_expires_at DATETIME(6) DEFAULT NULL COMMENT 'Refresh Token 过期时间' AFTER refresh_token_hash;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics
                 WHERE table_schema = DATABASE() AND table_name = 'identity_session' AND index_name = 'uk_identity_session_refresh') THEN
    ALTER TABLE identity_session ADD UNIQUE KEY uk_identity_session_refresh (refresh_token_hash);
  END IF;
END$$
DELIMITER ;

CALL riskflow_add_identity_session_refresh();
DROP PROCEDURE IF EXISTS riskflow_add_identity_session_refresh;
