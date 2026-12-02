package cn.zhixue.platform.service;
import cn.zhixue.platform.entity.SchoolClass;
import cn.zhixue.platform.mapper.SchoolClassMapper;
import cn.zhixue.platform.security.UserPrincipal;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Objects;
@Service
public class SchoolClassAccessService {
 private final SchoolClassMapper classes;
 public SchoolClassAccessService(SchoolClassMapper classes){this.classes=classes;}
 public List<SchoolClass> visibleClasses(UserPrincipal actor){
  LambdaQueryWrapper<SchoolClass> q=new LambdaQueryWrapper<SchoolClass>().eq(SchoolClass::getEnabled,true).orderByAsc(SchoolClass::getClassCode);
  if(actor!=null&&"TEACHER".equals(actor.getRole()))q.eq(SchoolClass::getCreatedBy,actor.getId());
  return classes.selectList(q);
 }
 public SchoolClass requireManageAccess(Long id,UserPrincipal actor){
  SchoolClass c=classes.selectById(id);if(c==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"班级不存在");
  if(actor==null||(!"ADMIN".equals(actor.getRole())&&!Objects.equals(c.getCreatedBy(),actor.getId())))
   throw new ResponseStatusException(HttpStatus.FORBIDDEN,"只能管理自己创建的班级");
  return c;
 }
 public List<Long> visibleClassIds(UserPrincipal actor){return visibleClasses(actor).stream().map(SchoolClass::getId).toList();}
}
