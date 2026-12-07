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
