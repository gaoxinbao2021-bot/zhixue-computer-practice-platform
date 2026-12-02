package cn.zhixue.platform.service;

import cn.zhixue.platform.entity.Exam;
import cn.zhixue.platform.entity.User;
import cn.zhixue.platform.mapper.ExamMapper;
import cn.zhixue.platform.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExamAccessServiceTest {
    private final ExamMapper exams = mock(ExamMapper.class);
    private final ExamAccessService access = new ExamAccessService(exams);

    @Test
    void teacherCanManageOwnExam() {
        Exam exam = exam(12L, 7L);
        when(exams.selectById(12L)).thenReturn(exam);
        assertSame(exam, access.requireManageAccess(12L, principal(7L, "TEACHER")));
    }

    @Test
    void teacherCannotManageAnotherTeachersExam() {
        when(exams.selectById(12L)).thenReturn(exam(12L, 7L));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> access.requireManageAccess(12L, principal(8L, "TEACHER")));
        assertEquals(403, error.getStatusCode().value());
    }

    @Test
    void administratorCanManageAnyExam() {
        Exam exam = exam(12L, 7L);
        when(exams.selectById(12L)).thenReturn(exam);
        assertSame(exam, access.requireManageAccess(12L, principal(99L, "ADMIN")));
    }

    private Exam exam(Long id, Long ownerId) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setCreatedBy(ownerId);
        return exam;
    }

    private UserPrincipal principal(Long id, String role) {
        User user = new User();
        user.setId(id);
        user.setUsername("user" + id);
        user.setPasswordHash("unused");
        user.setDisplayName("测试用户");
        user.setRole(role);
        user.setEnabled(true);
        return new UserPrincipal(user);
    }
}
