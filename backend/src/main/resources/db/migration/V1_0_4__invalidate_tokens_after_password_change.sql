-- V1.0.4: invalidate all existing JWT sessions after password change/reset.
-- Back up the database before running this migration.
ALTER TABLE sys_user
  ADD COLUMN token_version INT NOT NULL DEFAULT 0;
