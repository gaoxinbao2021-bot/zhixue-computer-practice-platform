package cn.zhixue.platform.controller;
import cn.zhixue.platform.dto.ApiDtos.CourseRequest;
import cn.zhixue.platform.entity.Course;
import cn.zhixue.platform.mapper.CourseMapper;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.AuditService;
import cn.zhixue.platform.service.CourseAccessService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController @RequestMapping("/api/courses")
public class CourseController {
 private final CourseMapper mapper;private final CourseAccessService access;private final AuditService audit;
 public CourseController(CourseMapper mapper,CourseAccessService access,AuditService audit){
  this.mapper=mapper;this.access=access;this.audit=audit;
 }
 @GetMapping public List<Course> list(@AuthenticationPrincipal UserPrincipal actor){return access.visibleCourses(actor);}
 @PostMapping @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public Course create(@Valid @RequestBody CourseRequest req,@AuthenticationPrincipal UserPrincipal actor){
  if(mapper.selectCount(new LambdaQueryWrapper<Course>().eq(Course::getCode,req.code()))>0)
   throw new ResponseStatusException(HttpStatus.CONFLICT,"课程代码已存在");
  Course c=new Course();c.setCode(req.code());c.setName(req.name());c.setDescription(req.description());
  c.setEnabled(true);c.setCreatedBy(actor.getId());mapper.insert(c);
  audit.record(actor,"COURSE_CREATED","COURSE","COURSE",c.getId(),"创建课程 "+c.getCode());return c;
 }
 @PutMapping("/{id}") @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public Course update(@PathVariable Long id,@Valid @RequestBody CourseRequest req,@AuthenticationPrincipal UserPrincipal actor){
  Course c=access.requireManageAccess(id,actor);
  if(mapper.selectCount(new LambdaQueryWrapper<Course>().eq(Course::getCode,req.code()).ne(Course::getId,id))>0)
   throw new ResponseStatusException(HttpStatus.CONFLICT,"课程代码已被使用");
  c.setCode(req.code());c.setName(req.name());c.setDescription(req.description());mapper.updateById(c);
  audit.record(actor,"COURSE_UPDATED","COURSE","COURSE",id,"修改课程 "+c.getCode());return c;
 }
 @DeleteMapping("/{id}") @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public void disable(@PathVariable Long id,@AuthenticationPrincipal UserPrincipal actor){
  Course c=access.requireManageAccess(id,actor);c.setEnabled(false);mapper.updateById(c);
  audit.record(actor,"COURSE_DISABLED","COURSE","COURSE",id,"停用课程 "+c.getCode());
 }
}
