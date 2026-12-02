package cn.zhixue.platform.service;

import cn.zhixue.platform.entity.ExamPaper;
import cn.zhixue.platform.entity.User;
import cn.zhixue.platform.mapper.ExamPaperMapper;
import cn.zhixue.platform.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaperAccessServiceTest {
    private final ExamPaperMapper papers = mock(ExamPaperMapper.class);
    private final PaperAccessService access = new PaperAccessService(papers);

    @Test void teacherCanManageOwnPaper() {
        ExamPaper paper = paper(5L, 12L);
        when(papers.selectById(5L)).thenReturn(paper);
        assertSame(paper, access.requireManageAccess(5L, principal(12L, "TEACHER")));
    }

    @Test void teacherCannotViewAnotherTeachersPaper() {
        when(papers.selectById(5L)).thenReturn(paper(5L, 12L));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> access.requireManageAccess(5L, principal(13L, "TEACHER")));
        assertEquals(403, error.getStatusCode().value());
    }

    @Test void administratorCanManageAnyPaper() {
        ExamPaper paper = paper(5L, 12L);
        when(papers.selectById(5L)).thenReturn(paper);
        assertSame(paper, access.requireManageAccess(5L, principal(1L, "ADMIN")));
    }

    private ExamPaper paper(Long id, Long ownerId) {
        ExamPaper paper = new ExamPaper();
        paper.setId(id);
        paper.setCreatedBy(ownerId);
        return paper;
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
