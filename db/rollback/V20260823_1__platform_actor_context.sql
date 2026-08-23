UPDATE identity_session
SET session_purpose = 'ADMIN_API'
WHERE session_purpose = 'PLATFORM_ADMIN';

ALTER TABLE identity_session
  MODIFY COLUMN session_purpose
    ENUM('WEB','ADMIN_API','SUPPORT_TOOL','EMERGENCY_TOOL') NOT NULL DEFAULT 'WEB';

UPDATE audit_log
SET actor_type = 'USER'
WHERE actor_type = 'PLATFORM';

ALTER TABLE audit_log
  MODIFY COLUMN actor_type
    ENUM('USER','SYSTEM','TASK','WEBHOOK','JOB') NOT NULL DEFAULT 'USER';
