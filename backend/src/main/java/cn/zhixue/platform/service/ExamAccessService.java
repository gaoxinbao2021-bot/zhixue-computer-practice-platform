package cn.zhixue.platform.service;

import cn.zhixue.platform.entity.Exam;
import cn.zhixue.platform.mapper.ExamMapper;
import cn.zhixue.platform.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.Objects;

/** Enforces teacher ownership for exam management and grading endpoints. */
@Service
public class ExamAccessService {
    private final ExamMapper exams;

    public ExamAccessService(ExamMapper exams) {
        this.exams = exams;
    }

    public Exam requireManageAccess(Long examId, UserPrincipal actor) {
        Exam exam = exams.selectById(examId);
        if (exam == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "考试不存在");
        }
        if (actor == null || (!"ADMIN".equals(actor.getRole())
                && !Objects.equals(exam.getCreatedBy(), actor.getId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只能管理自己创建的考试");
        }
        return exam;
    }
}
