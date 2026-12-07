-- V1.0.8: expiring leases for crash-recoverable asynchronous evaluation queues
ALTER TABLE program_submission
  ADD COLUMN lease_owner VARCHAR(64) NULL,
  ADD COLUMN lease_until DATETIME NULL,
  ADD COLUMN evaluation_attempts INT NOT NULL DEFAULT 0,
  ADD COLUMN last_error VARCHAR(1000) NULL,
  ADD INDEX idx_program_submission_lease(status,lease_until,id);

ALTER TABLE sql_submission
  ADD COLUMN lease_owner VARCHAR(64) NULL,
  ADD COLUMN lease_until DATETIME NULL,
  ADD COLUMN evaluation_attempts INT NOT NULL DEFAULT 0,
  ADD COLUMN last_error VARCHAR(1000) NULL,
  ADD INDEX idx_sql_submission_lease(status,lease_until,id);

ALTER TABLE command_submission
  ADD COLUMN lease_owner VARCHAR(64) NULL,
  ADD COLUMN lease_until DATETIME NULL,
  ADD COLUMN evaluation_attempts INT NOT NULL DEFAULT 0,
  ADD COLUMN last_error VARCHAR(1000) NULL,
  ADD INDEX idx_command_submission_lease(status,lease_until,id);
