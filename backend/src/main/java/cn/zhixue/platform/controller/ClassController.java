package cn.zhixue.platform.controller;
import cn.zhixue.platform.entity.SchoolClass;
import cn.zhixue.platform.mapper.SchoolClassMapper;
import cn.zhixue.platform.security.UserPrincipal;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
@RestController @RequestMapping("/api/classes")
public class ClassController {
 public record ClassRequest(@NotBlank String classCode,@NotBlank String className,String gradeName){}
 private final SchoolClassMapper mapper;
 public ClassController(SchoolClassMapper mapper){this.mapper=mapper;}
 @GetMapping @PreAuthorize("hasAnyRole('ADMIN','TEACHER')") public List<SchoolClass> list(){
  return mapper.selectList(new LambdaQueryWrapper<SchoolClass>().eq(SchoolClass::getEnabled,true).orderByAsc(SchoolClass::getClassCode));
 }
 @PostMapping @PreAuthorize("hasAnyRole('ADMIN','TEACHER')") public SchoolClass create(@Valid @RequestBody ClassRequest req,@AuthenticationPrincipal UserPrincipal p){
  if(mapper.selectCount(new LambdaQueryWrapper<SchoolClass>().eq(SchoolClass::getClassCode,req.classCode()))>0)
   throw new ResponseStatusException(HttpStatus.CONFLICT,"班级代码已存在");
  SchoolClass c=new SchoolClass();c.setClassCode(req.classCode());c.setClassName(req.className());c.setGradeName(req.gradeName());c.setEnabled(true);c.setCreatedBy(p.getId());mapper.insert(c);return c;
 }
 @PutMapping("/{id}") @PreAuthorize("hasAnyRole('ADMIN','TEACHER')") public SchoolClass update(@PathVariable Long id,@Valid @RequestBody ClassRequest req){
  SchoolClass c=mapper.selectById(id);if(c==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  c.setClassCode(req.classCode());c.setClassName(req.className());c.setGradeName(req.gradeName());mapper.updateById(c);return c;
 }
}