package cn.zhixue.platform.service;

import cn.zhixue.platform.entity.Course;
import cn.zhixue.platform.entity.User;
import cn.zhixue.platform.mapper.CourseMapper;
import cn.zhixue.platform.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CourseAccessServiceTest {
    private final CourseMapper mapper = mock(CourseMapper.class);
    private final CourseAccessService access = new CourseAccessService(mapper);

    @Test void teacherSeesOnlyOwnCourses() {
        when(mapper.selectList(any())).thenReturn(List.of(course(1L, 7L)));
        assertEquals(List.of(1L), access.visibleCourseIds(principal(7L, "TEACHER")));
    }

    @Test void teacherCannotManageAnotherTeachersCourse() {
        when(mapper.selectById(1L)).thenReturn(course(1L, 7L));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> access.requireManageAccess(1L, principal(8L, "TEACHER")));
        assertEquals(403, ex.getStatusCode().value());
    }

    @Test void administratorCanManageAnyCourse() {
        Course c = course(1L, 7L);
        when(mapper.selectById(1L)).thenReturn(c);
        assertSame(c, access.requireManageAccess(1L, principal(99L, "ADMIN")));
    }

    private Course course(Long id, Long owner) {
        Course c = new Course(); c.setId(id); c.setCreatedBy(owner); c.setEnabled(true); return c;
    }
    private UserPrincipal principal(Long id, String role) {
        User u = new User(); u.setId(id); u.setUsername("user"+id); u.setRole(role);
        u.setPasswordHash("unused"); u.setDisplayName("测试用户"); u.setEnabled(true);
        return new UserPrincipal(u);
    }
}
