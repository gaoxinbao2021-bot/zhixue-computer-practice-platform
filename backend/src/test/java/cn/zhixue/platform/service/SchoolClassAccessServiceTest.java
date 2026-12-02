package cn.zhixue.platform.service;

import cn.zhixue.platform.entity.SchoolClass;
import cn.zhixue.platform.entity.User;
import cn.zhixue.platform.mapper.SchoolClassMapper;
import cn.zhixue.platform.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SchoolClassAccessServiceTest {
    private final SchoolClassMapper mapper = mock(SchoolClassMapper.class);
    private final SchoolClassAccessService access = new SchoolClassAccessService(mapper);

    @Test void teacherSeesOnlyOwnClasses() {
        when(mapper.selectList(any())).thenReturn(List.of(aClass(1L, 7L)));
        assertEquals(List.of(1L), access.visibleClassIds(principal(7L, "TEACHER")));
    }

    @Test void teacherCannotManageAnotherTeachersClass() {
        when(mapper.selectById(2L)).thenReturn(aClass(2L, 7L));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
            () -> access.requireManageAccess(2L, principal(8L, "TEACHER")));
        assertEquals(403, ex.getStatusCode().value());
    }

    @Test void administratorCanManageAnyClass() {
        SchoolClass c = aClass(2L, 7L);
        when(mapper.selectById(2L)).thenReturn(c);
        assertSame(c, access.requireManageAccess(2L, principal(1L, "ADMIN")));
    }

    private SchoolClass aClass(Long id, Long owner) {
        SchoolClass c = new SchoolClass(); c.setId(id); c.setCreatedBy(owner); c.setEnabled(true); return c;
    }
    private UserPrincipal principal(Long id, String role) {
        User u = new User(); u.setId(id); u.setUsername("u"+id); u.setRole(role);
        u.setDisplayName("测试用户"); u.setPasswordHash("unused"); u.setEnabled(true);
        return new UserPrincipal(u);
    }
}
