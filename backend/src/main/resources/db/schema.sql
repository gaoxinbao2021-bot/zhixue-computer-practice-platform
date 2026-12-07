CREATE TABLE IF NOT EXISTS school_class (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, class_code VARCHAR(64) NOT NULL UNIQUE, class_name VARCHAR(120) NOT NULL,
 grade_name VARCHAR(60), enabled TINYINT(1) NOT NULL DEFAULT 1, created_by BIGINT,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS sys_user (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, username VARCHAR(64) NOT NULL UNIQUE, password_hash VARCHAR(100) NOT NULL,
 display_name VARCHAR(100) NOT NULL, role VARCHAR(20) NOT NULL, enabled TINYINT(1) NOT NULL DEFAULT 1,
 must_change_password TINYINT(1) NOT NULL DEFAULT 0, token_version INT NOT NULL DEFAULT 0, class_id BIGINT NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT fk_user_class FOREIGN KEY(class_id) REFERENCES school_class(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS course (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, code VARCHAR(64) NOT NULL UNIQUE, name VARCHAR(120) NOT NULL,
 description TEXT, enabled TINYINT(1) NOT NULL DEFAULT 1, created_by BIGINT,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS question (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, course_id BIGINT NOT NULL, type VARCHAR(40) NOT NULL,
 title VARCHAR(500) NOT NULL, content LONGTEXT, options_json JSON NULL, answer_json JSON NULL, analysis LONGTEXT,
 difficulty VARCHAR(20) DEFAULT 'MEDIUM', default_score INT NOT NULL DEFAULT 5,
 status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE', created_by BIGINT,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 INDEX idx_question_course_type(course_id,type), INDEX idx_question_status(status),
 CONSTRAINT fk_question_course FOREIGN KEY(course_id) REFERENCES course(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS question_tag (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, name VARCHAR(80) NOT NULL, category VARCHAR(60), color VARCHAR(20),
 enabled TINYINT(1) NOT NULL DEFAULT 1, UNIQUE KEY uk_tag_category_name(category,name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS question_tag_relation (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, question_id BIGINT NOT NULL, tag_id BIGINT NOT NULL,
 UNIQUE KEY uk_question_tag(question_id,tag_id), INDEX idx_tag_question(tag_id,question_id),
 CONSTRAINT fk_qtr_question FOREIGN KEY(question_id) REFERENCES question(id) ON DELETE CASCADE,
 CONSTRAINT fk_qtr_tag FOREIGN KEY(tag_id) REFERENCES question_tag(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS exam_paper (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, title VARCHAR(200) NOT NULL, course_id BIGINT NOT NULL,
 description TEXT, total_score INT NOT NULL, status VARCHAR(20) NOT NULL DEFAULT 'DRAFT', created_by BIGINT,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, CONSTRAINT fk_paper_course FOREIGN KEY(course_id) REFERENCES course(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS exam_paper_question (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, paper_id BIGINT NOT NULL, question_id BIGINT NOT NULL,
 sort_no INT NOT NULL, score INT NOT NULL, snapshot_type VARCHAR(40) NOT NULL,
 snapshot_title VARCHAR(500) NOT NULL, snapshot_content LONGTEXT, snapshot_options_json JSON NULL,
 snapshot_answer_json JSON NULL, snapshot_analysis LONGTEXT,
 INDEX idx_pq_paper_sort(paper_id,sort_no),
 CONSTRAINT fk_pq_paper FOREIGN KEY(paper_id) REFERENCES exam_paper(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS exam (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, paper_id BIGINT NOT NULL, title VARCHAR(200) NOT NULL,
 start_time DATETIME NOT NULL, end_time DATETIME NOT NULL, duration_minutes INT NOT NULL,
 max_attempts INT NOT NULL DEFAULT 1, publish_scores TINYINT(1) NOT NULL DEFAULT 0,
 shuffle_questions TINYINT(1) NOT NULL DEFAULT 0, status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
 created_by BIGINT, created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_exam_window(status,start_time,end_time),
 CONSTRAINT fk_exam_paper FOREIGN KEY(paper_id) REFERENCES exam_paper(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS exam_class (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, exam_id BIGINT NOT NULL, class_id BIGINT NOT NULL,
 UNIQUE KEY uk_exam_class(exam_id,class_id), INDEX idx_class_exam(class_id,exam_id),
 CONSTRAINT fk_exam_class_exam FOREIGN KEY(exam_id) REFERENCES exam(id) ON DELETE CASCADE,
 CONSTRAINT fk_exam_class_class FOREIGN KEY(class_id) REFERENCES school_class(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS exam_attempt (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, exam_id BIGINT NOT NULL, user_id BIGINT NOT NULL,
 started_at DATETIME NOT NULL, submitted_at DATETIME, status VARCHAR(30) NOT NULL,
 objective_score INT NOT NULL DEFAULT 0, final_score INT NOT NULL DEFAULT 0,
 INDEX idx_attempt_exam_user(exam_id,user_id),
 CONSTRAINT fk_attempt_exam FOREIGN KEY(exam_id) REFERENCES exam(id),
 CONSTRAINT fk_attempt_user FOREIGN KEY(user_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS exam_student_answer (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, attempt_id BIGINT NOT NULL, paper_question_id BIGINT NOT NULL,
 answer_text LONGTEXT, score INT NOT NULL DEFAULT 0, correct TINYINT(1) NULL,
 manual_pending TINYINT(1) NOT NULL DEFAULT 0, teacher_comment TEXT,
 UNIQUE KEY uk_attempt_question(attempt_id,paper_question_id),
 CONSTRAINT fk_answer_attempt FOREIGN KEY(attempt_id) REFERENCES exam_attempt(id) ON DELETE CASCADE,
 CONSTRAINT fk_answer_question FOREIGN KEY(paper_question_id) REFERENCES exam_paper_question(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS code_submission (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, user_id BIGINT NOT NULL, language VARCHAR(30) NOT NULL,
 source_code LONGTEXT NOT NULL, stdin LONGTEXT, judge_token VARCHAR(100) NOT NULL UNIQUE,
 status VARCHAR(40) NOT NULL DEFAULT 'QUEUED', result_json JSON NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 INDEX idx_code_user_created(user_id,created_at),
 CONSTRAINT fk_code_user FOREIGN KEY(user_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS mysql_lab_environment (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 user_id BIGINT NOT NULL,
 session_key CHAR(32) NOT NULL UNIQUE,
 schema_name VARCHAR(64) NOT NULL UNIQUE,
 db_username VARCHAR(64) NOT NULL UNIQUE,
 dataset VARCHAR(30) NOT NULL DEFAULT 'SCHOOL',
 status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
 active_user_id BIGINT GENERATED ALWAYS AS (CASE WHEN status='ACTIVE' THEN user_id ELSE NULL END) STORED,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 last_active_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uk_lab_single_active_user(active_user_id),
 INDEX idx_lab_user_status(user_id,status),
 CONSTRAINT fk_lab_user FOREIGN KEY(user_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


CREATE TABLE IF NOT EXISTS sys_audit_log (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, actor_user_id BIGINT NULL, actor_username VARCHAR(64),
 action VARCHAR(64) NOT NULL, module VARCHAR(64) NOT NULL, target_type VARCHAR(64), target_id BIGINT NULL,
 detail VARCHAR(1000), ip_address VARCHAR(64), user_agent VARCHAR(255),
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_audit_created(created_at), INDEX idx_audit_actor(actor_user_id,created_at),
 INDEX idx_audit_module(module,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


-- V1.0.5: multi-language program test-case snapshots and asynchronous evaluation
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


-- V1.0.6: isolated MySQL SQL test-case snapshots and asynchronous evaluation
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


-- V1.0.7 command-line auto evaluation
CREATE TABLE IF NOT EXISTS command_test_case (id BIGINT PRIMARY KEY AUTO_INCREMENT,question_id BIGINT NOT NULL,sort_no INT NOT NULL,shell VARCHAR(20) NOT NULL,setup_script LONGTEXT,validation_script LONGTEXT NOT NULL,expected_output LONGTEXT NOT NULL,expected_exit_code INT NOT NULL DEFAULT 0,weight INT NOT NULL DEFAULT 1,hidden TINYINT(1) NOT NULL DEFAULT 1,timeout_seconds INT NOT NULL DEFAULT 5,created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,INDEX idx_command_case_question(question_id,sort_no),CONSTRAINT fk_command_case_question FOREIGN KEY(question_id) REFERENCES question(id) ON DELETE CASCADE) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS exam_command_test_case (id BIGINT PRIMARY KEY AUTO_INCREMENT,paper_question_id BIGINT NOT NULL,sort_no INT NOT NULL,shell VARCHAR(20) NOT NULL,setup_script LONGTEXT,validation_script LONGTEXT NOT NULL,expected_output LONGTEXT NOT NULL,expected_exit_code INT NOT NULL DEFAULT 0,weight INT NOT NULL DEFAULT 1,hidden TINYINT(1) NOT NULL DEFAULT 1,timeout_seconds INT NOT NULL DEFAULT 5,INDEX idx_exam_command_case_question(paper_question_id,sort_no),CONSTRAINT fk_exam_command_case_question FOREIGN KEY(paper_question_id) REFERENCES exam_paper_question(id) ON DELETE CASCADE) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS command_submission (id BIGINT PRIMARY KEY AUTO_INCREMENT,attempt_id BIGINT NOT NULL,paper_question_id BIGINT NOT NULL,user_id BIGINT NOT NULL,source_command LONGTEXT NOT NULL,status VARCHAR(40) NOT NULL DEFAULT 'QUEUED',score INT NOT NULL DEFAULT 0,max_score INT NOT NULL DEFAULT 0,passed_cases INT NOT NULL DEFAULT 0,total_cases INT NOT NULL DEFAULT 0,created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,INDEX idx_command_submission_attempt_question(attempt_id,paper_question_id,id),INDEX idx_command_submission_status(status,id),CONSTRAINT fk_command_submission_attempt FOREIGN KEY(attempt_id) REFERENCES exam_attempt(id) ON DELETE CASCADE,CONSTRAINT fk_command_submission_question FOREIGN KEY(paper_question_id) REFERENCES exam_paper_question(id),CONSTRAINT fk_command_submission_user FOREIGN KEY(user_id) REFERENCES sys_user(id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS command_submission_case (id BIGINT PRIMARY KEY AUTO_INCREMENT,submission_id BIGINT NOT NULL,test_case_id BIGINT NOT NULL,sort_no INT NOT NULL,status VARCHAR(40) NOT NULL DEFAULT 'QUEUED',passed TINYINT(1) NULL,awarded_score INT NOT NULL DEFAULT 0,actual_output LONGTEXT,stderr LONGTEXT,error_message VARCHAR(1200) NULL,elapsed_ms BIGINT NULL,created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,INDEX idx_command_case_submission(submission_id,sort_no),INDEX idx_command_case_queue(status,id),CONSTRAINT fk_command_submission_case_submission FOREIGN KEY(submission_id) REFERENCES command_submission(id) ON DELETE CASCADE,CONSTRAINT fk_command_submission_case_test FOREIGN KEY(test_case_id) REFERENCES exam_command_test_case(id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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

-- V1.0.9: teaching practice tasks, immutable student process logs and two-part assessment
CREATE TABLE IF NOT EXISTS practice_task (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, course_id BIGINT NOT NULL, title VARCHAR(200) NOT NULL,
 description LONGTEXT NOT NULL, objectives TEXT NULL, rubric_text TEXT NULL,
 total_score INT NOT NULL DEFAULT 100, process_max_score INT NOT NULL DEFAULT 40,
 due_at DATETIME NULL, status VARCHAR(20) NOT NULL DEFAULT 'DRAFT', created_by BIGINT NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 INDEX idx_practice_task_owner_status(created_by,status), INDEX idx_practice_task_status_due(status,due_at),
 CONSTRAINT fk_practice_task_course FOREIGN KEY(course_id) REFERENCES course(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS practice_task_class (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, task_id BIGINT NOT NULL, class_id BIGINT NOT NULL,
 UNIQUE KEY uk_practice_task_class(task_id,class_id), INDEX idx_practice_task_class_class(class_id,task_id),
 CONSTRAINT fk_practice_task_class_task FOREIGN KEY(task_id) REFERENCES practice_task(id) ON DELETE CASCADE,
 CONSTRAINT fk_practice_task_class_class FOREIGN KEY(class_id) REFERENCES school_class(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS practice_task_submission (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, task_id BIGINT NOT NULL, student_id BIGINT NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'DRAFT', work_content LONGTEXT NULL, reflection TEXT NULL,
 process_score INT NOT NULL DEFAULT 0, result_score INT NOT NULL DEFAULT 0, score INT NOT NULL DEFAULT 0,
 teacher_comment TEXT NULL, graded_by BIGINT NULL, submitted_at DATETIME NULL, graded_at DATETIME NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 UNIQUE KEY uk_practice_task_student(task_id,student_id), INDEX idx_practice_task_submission_status(task_id,status,submitted_at),
 CONSTRAINT fk_practice_submission_task FOREIGN KEY(task_id) REFERENCES practice_task(id) ON DELETE CASCADE,
 CONSTRAINT fk_practice_submission_student FOREIGN KEY(student_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS practice_task_progress (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, task_id BIGINT NOT NULL, student_id BIGINT NOT NULL,
 stage VARCHAR(20) NOT NULL, content VARCHAR(2000) NOT NULL, evidence_reference VARCHAR(500) NULL,
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_practice_progress_student(task_id,student_id,created_at,id),
 CONSTRAINT fk_practice_progress_task FOREIGN KEY(task_id) REFERENCES practice_task(id) ON DELETE CASCADE,
 CONSTRAINT fk_practice_progress_student FOREIGN KEY(student_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
