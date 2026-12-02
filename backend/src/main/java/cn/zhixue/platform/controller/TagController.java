package cn.zhixue.platform.controller;
import cn.zhixue.platform.dto.ApiDtos.TagRequest;
import cn.zhixue.platform.entity.Tag;
import cn.zhixue.platform.mapper.TagMapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
@RestController @RequestMapping("/api/tags")
public class TagController {
 private final TagMapper mapper;
 public TagController(TagMapper mapper){this.mapper=mapper;}
 @GetMapping public List<Tag> list(){return mapper.selectList(null);}
 @PostMapping @PreAuthorize("hasAnyRole('ADMIN','TEACHER')") public Tag create(@Valid @RequestBody TagRequest req){
  Tag t=new Tag();t.setName(req.name());t.setCategory(req.category());t.setColor(req.color());t.setEnabled(true);mapper.insert(t);return t;
 }
 @PutMapping("/{id}") @PreAuthorize("hasAnyRole('ADMIN','TEACHER')") public Tag update(@PathVariable Long id,@Valid @RequestBody TagRequest req){
  Tag t=mapper.selectById(id);if(t==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  t.setName(req.name());t.setCategory(req.category());t.setColor(req.color());mapper.updateById(t);return t;
 }
 @DeleteMapping("/{id}") @PreAuthorize("hasRole('ADMIN')") public void delete(@PathVariable Long id){mapper.deleteById(id);}
}