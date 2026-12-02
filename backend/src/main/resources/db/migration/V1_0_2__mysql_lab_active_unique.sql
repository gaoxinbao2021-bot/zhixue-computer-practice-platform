-- V1.0.2: enforce at most one ACTIVE MySQL Lab environment per student.
-- BACK UP THE DATABASE FIRST.
-- Preflight: resolve rows returned by this query before applying the unique key.
SELECT user_id, COUNT(*) AS active_environment_count
FROM mysql_lab_environment
WHERE status = 'ACTIVE'
GROUP BY user_id
HAVING COUNT(*) > 1;

-- Run only when the preflight query returns no rows.
ALTER TABLE mysql_lab_environment
  ADD COLUMN active_user_id BIGINT
    GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN user_id ELSE NULL END) STORED,
  ADD UNIQUE KEY uk_lab_single_active_user (active_user_id);
