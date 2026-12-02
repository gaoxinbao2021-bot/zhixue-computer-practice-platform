package cn.zhixue.platform.controller;
import cn.zhixue.platform.entity.SchoolClass;
import cn.zhixue.platform.mapper.SchoolClassMapper;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.AuditService;
import cn.zhixue.platform.service.SchoolClassAccessService;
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
 private final SchoolClassAccessService access;
 private final AuditService audit;
 public ClassController(SchoolClassMapper mapper,SchoolClassAccessService access,AuditService audit){
  this.mapper=mapper;this.access=access;this.audit=audit;
 }
 @GetMapping @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public List<SchoolClass> list(@AuthenticationPrincipal UserPrincipal actor){ return access.visibleClasses(actor); }
 @PostMapping @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public SchoolClass create(@Valid @RequestBody ClassRequest req,@AuthenticationPrincipal UserPrincipal actor){
  if(mapper.selectCount(new LambdaQueryWrapper<SchoolClass>().eq(SchoolClass::getClassCode,req.classCode()))>0)
   throw new ResponseStatusException(HttpStatus.CONFLICT,"班级代码已存在");
  SchoolClass c=new SchoolClass();c.setClassCode(req.classCode());c.setClassName(req.className());
  c.setGradeName(req.gradeName());c.setEnabled(true);c.setCreatedBy(actor.getId());mapper.insert(c);
  audit.record(actor,"CLASS_CREATED","CLASS","CLASS",c.getId(),"创建班级 "+c.getClassCode());
  return c;
 }
 @PutMapping("/{id}") @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public SchoolClass update(@PathVariable Long id,@Valid @RequestBody ClassRequest req,@AuthenticationPrincipal UserPrincipal actor){
  SchoolClass c=access.requireManageAccess(id,actor);
  if(mapper.selectCount(new LambdaQueryWrapper<SchoolClass>().eq(SchoolClass::getClassCode,req.classCode()).ne(SchoolClass::getId,id))>0)
   throw new ResponseStatusException(HttpStatus.CONFLICT,"班级代码已被使用");
  c.setClassCode(req.classCode());c.setClassName(req.className());c.setGradeName(req.gradeName());mapper.updateById(c);
  audit.record(actor,"CLASS_UPDATED","CLASS","CLASS",id,"修改班级 "+c.getClassCode());return c;
 }
 @DeleteMapping("/{id}") @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public void disable(@PathVariable Long id,@AuthenticationPrincipal UserPrincipal actor){
  SchoolClass c=access.requireManageAccess(id,actor);c.setEnabled(false);mapper.updateById(c);
  audit.record(actor,"CLASS_DISABLED","CLASS","CLASS",id,"停用班级 "+c.getClassCode());
 }
}
