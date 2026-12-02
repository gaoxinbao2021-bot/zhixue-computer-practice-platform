CREATE TABLE IF NOT EXISTS sql_test_case (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 question_id BIGINT NOT NULL,
 sort_no INT NOT NULL,
 setup_sql LONGTEXT,
 validation_sql LONGTEXT NOT NULL,
 expected_result_json JSON NOT NULL,
 weight INT NOT NULL DEFAULT 1,
 hidden TINYINT(1) NOT NULL DEFAULT 1,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_sql_case_question(question_id,sort_no),
 CONSTRAINT fk_sql_case_question FOREIGN KEY(question_id) REFERENCES question(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS exam_sql_test_case (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 paper_question_id BIGINT NOT NULL,
 sort_no INT NOT NULL,
 setup_sql LONGTEXT,
 validation_sql LONGTEXT NOT NULL,
 expected_result_json JSON NOT NULL,
 weight INT NOT NULL DEFAULT 1,
 hidden TINYINT(1) NOT NULL DEFAULT 1,
 INDEX idx_exam_sql_case_question(paper_question_id,sort_no),
 CONSTRAINT fk_exam_sql_case_question FOREIGN KEY(paper_question_id) REFERENCES exam_paper_question(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sql_submission (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 attempt_id BIGINT NOT NULL,
 paper_question_id BIGINT NOT NULL,
 user_id BIGINT NOT NULL,
 source_sql LONGTEXT NOT NULL,
 status VARCHAR(40) NOT NULL DEFAULT 'QUEUED',
 score INT NOT NULL DEFAULT 0,
 max_score INT NOT NULL DEFAULT 0,
 passed_cases INT NOT NULL DEFAULT 0,
 total_cases INT NOT NULL DEFAULT 0,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 INDEX idx_sql_submission_attempt_question(attempt_id,paper_question_id,id),
 INDEX idx_sql_submission_status(status,id),
 CONSTRAINT fk_sql_submission_attempt FOREIGN KEY(attempt_id) REFERENCES exam_attempt(id) ON DELETE CASCADE,
 CONSTRAINT fk_sql_submission_question FOREIGN KEY(paper_question_id) REFERENCES exam_paper_question(id),
 CONSTRAINT fk_sql_submission_user FOREIGN KEY(user_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sql_submission_case (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 submission_id BIGINT NOT NULL,
 test_case_id BIGINT NOT NULL,
 sort_no INT NOT NULL,
 status VARCHAR(40) NOT NULL DEFAULT 'QUEUED',
 passed TINYINT(1) NULL,
 awarded_score INT NOT NULL DEFAULT 0,
 actual_result_json JSON NULL,
 error_message VARCHAR(1200) NULL,
 elapsed_ms BIGINT NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 INDEX idx_sql_case_submission(submission_id,sort_no),
 INDEX idx_sql_case_queue(status,id),
 CONSTRAINT fk_sql_submission_case_submission FOREIGN KEY(submission_id) REFERENCES sql_submission(id) ON DELETE CASCADE,
 CONSTRAINT fk_sql_submission_case_test FOREIGN KEY(test_case_id) REFERENCES exam_sql_test_case(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
