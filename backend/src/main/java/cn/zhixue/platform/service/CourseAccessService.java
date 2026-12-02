package cn.zhixue.platform.service;

import cn.zhixue.platform.entity.Course;
import cn.zhixue.platform.mapper.CourseMapper;
import cn.zhixue.platform.security.UserPrincipal;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Objects;

@Service
public class CourseAccessService {
    private final CourseMapper courses;
    public CourseAccessService(CourseMapper courses) { this.courses = courses; }

    public List<Course> visibleCourses(UserPrincipal actor) {
        LambdaQueryWrapper<Course> query = new LambdaQueryWrapper<Course>()
            .eq(Course::getEnabled, true).orderByAsc(Course::getCode);
        if (actor != null && "TEACHER".equals(actor.getRole())) query.eq(Course::getCreatedBy, actor.getId());
        return courses.selectList(query);
    }

    public Course requireManageAccess(Long id, UserPrincipal actor) {
        Course course = courses.selectById(id);
        if (course == null || !Boolean.TRUE.equals(course.getEnabled())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "课程不存在或已停用");
        }
        if (actor == null || (!"ADMIN".equals(actor.getRole())
            && !Objects.equals(course.getCreatedBy(), actor.getId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只能管理自己创建的课程");
        }
        return course;
    }

    public List<Long> visibleCourseIds(UserPrincipal actor) {
        return visibleCourses(actor).stream().map(Course::getId).toList();
    }
}
