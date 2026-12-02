-- V1.0.3: account password lifecycle and audit trail.
-- Back up the database before running this migration.
ALTER TABLE sys_user
  ADD COLUMN must_change_password TINYINT(1) NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS sys_audit_log (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, actor_user_id BIGINT NULL, actor_username VARCHAR(64),
 action VARCHAR(64) NOT NULL, module VARCHAR(64) NOT NULL, target_type VARCHAR(64), target_id BIGINT NULL,
 detail VARCHAR(1000), ip_address VARCHAR(64), user_agent VARCHAR(255),
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_audit_created(created_at), INDEX idx_audit_actor(actor_user_id,created_at),
 INDEX idx_audit_module(module,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
