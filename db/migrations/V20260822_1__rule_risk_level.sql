ALTER TABLE rule_definition
  ADD COLUMN risk_level ENUM('LOW','MEDIUM','HIGH','CRITICAL') NOT NULL DEFAULT 'HIGH'
  AFTER rule_type;

UPDATE rule_definition
SET risk_level = CASE action_recommendation
  WHEN 'ALLOW' THEN 'LOW'
  WHEN 'WARN' THEN 'MEDIUM'
  WHEN 'DISABLE' THEN 'CRITICAL'
  WHEN 'BLOCK' THEN 'CRITICAL'
  ELSE 'HIGH'
END;
