CREATE TABLE IF NOT EXISTS program_test_case (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 question_id BIGINT NOT NULL,
 sort_no INT NOT NULL,
 input_text LONGTEXT,
 expected_output LONGTEXT NOT NULL,
 weight INT NOT NULL DEFAULT 1,
 hidden TINYINT(1) NOT NULL DEFAULT 1,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_program_case_question(question_id,sort_no),
 CONSTRAINT fk_program_case_question FOREIGN KEY(question_id) REFERENCES question(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS exam_program_test_case (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 paper_question_id BIGINT NOT NULL,
 sort_no INT NOT NULL,
 input_text LONGTEXT,
 expected_output LONGTEXT NOT NULL,
 weight INT NOT NULL DEFAULT 1,
 hidden TINYINT(1) NOT NULL DEFAULT 1,
 INDEX idx_exam_program_case_question(paper_question_id,sort_no),
 CONSTRAINT fk_exam_program_case_question FOREIGN KEY(paper_question_id) REFERENCES exam_paper_question(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS program_submission (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 attempt_id BIGINT NOT NULL,
 paper_question_id BIGINT NOT NULL,
 user_id BIGINT NOT NULL,
 language VARCHAR(30) NOT NULL,
 source_code LONGTEXT NOT NULL,
 status VARCHAR(40) NOT NULL DEFAULT 'QUEUED',
 score INT NOT NULL DEFAULT 0,
 max_score INT NOT NULL DEFAULT 0,
 passed_cases INT NOT NULL DEFAULT 0,
 total_cases INT NOT NULL DEFAULT 0,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 INDEX idx_program_submission_attempt_question(attempt_id,paper_question_id,id),
 INDEX idx_program_submission_status(status,id),
 CONSTRAINT fk_program_submission_attempt FOREIGN KEY(attempt_id) REFERENCES exam_attempt(id) ON DELETE CASCADE,
 CONSTRAINT fk_program_submission_question FOREIGN KEY(paper_question_id) REFERENCES exam_paper_question(id),
 CONSTRAINT fk_program_submission_user FOREIGN KEY(user_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS program_submission_case (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 submission_id BIGINT NOT NULL,
 test_case_id BIGINT NOT NULL,
 sort_no INT NOT NULL,
 judge_token VARCHAR(100) NULL,
 status VARCHAR(40) NOT NULL DEFAULT 'SUBMITTED',
 passed TINYINT(1) NULL,
 awarded_score INT NOT NULL DEFAULT 0,
 actual_output LONGTEXT,
 stderr LONGTEXT,
 compile_output LONGTEXT,
 execution_time DECIMAL(10,4) NULL,
 memory_kb INT NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 INDEX idx_program_case_submission(submission_id,sort_no),
 INDEX idx_program_case_pending(status,id),
 CONSTRAINT fk_program_submission_case_submission FOREIGN KEY(submission_id) REFERENCES program_submission(id) ON DELETE CASCADE,
 CONSTRAINT fk_program_submission_case_test FOREIGN KEY(test_case_id) REFERENCES exam_program_test_case(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
