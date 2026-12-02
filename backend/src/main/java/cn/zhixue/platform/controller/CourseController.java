package cn.zhixue.platform.controller;
import cn.zhixue.platform.dto.ApiDtos.CourseRequest;
import cn.zhixue.platform.entity.Course;
import cn.zhixue.platform.mapper.CourseMapper;
import cn.zhixue.platform.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
@RestController @RequestMapping("/api/courses")
public class CourseController {
 private final CourseMapper mapper;
 public CourseController(CourseMapper mapper){this.mapper=mapper;}
 @GetMapping public List<Course> list(){return mapper.selectList(null);}
 @PostMapping @PreAuthorize("hasAnyRole('ADMIN','TEACHER')") public Course create(@Valid @RequestBody CourseRequest req,@AuthenticationPrincipal UserPrincipal p){
  Course c=new Course();c.setCode(req.code());c.setName(req.name());c.setDescription(req.description());c.setEnabled(true);c.setCreatedBy(p.getId());mapper.insert(c);return c;
 }
 @PutMapping("/{id}") @PreAuthorize("hasAnyRole('ADMIN','TEACHER')") public Course update(@PathVariable Long id,@Valid @RequestBody CourseRequest req){
  Course c=mapper.selectById(id);if(c==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  c.setCode(req.code());c.setName(req.name());c.setDescription(req.description());mapper.updateById(c);return c;
 }
}