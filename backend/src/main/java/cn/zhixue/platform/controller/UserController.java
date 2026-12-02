package cn.zhixue.platform.controller;
import cn.zhixue.platform.entity.User;
import cn.zhixue.platform.mapper.UserMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
@RestController @RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {
 public record CreateUserRequest(@NotBlank String username,@NotBlank @Size(min=12) String password,
  @NotBlank String displayName,@NotBlank String role,Long classId){}
 public record UserView(Long id,String username,String displayName,String role,Long classId,Boolean enabled){}
 private final UserMapper users;private final PasswordEncoder encoder;private final cn.zhixue.platform.mapper.SchoolClassMapper classes;
 public UserController(UserMapper users,PasswordEncoder encoder,cn.zhixue.platform.mapper.SchoolClassMapper classes){this.users=users;this.encoder=encoder;this.classes=classes;}
 @GetMapping public List<UserView> list(){
  return users.selectList(null).stream().map(u->new UserView(u.getId(),u.getUsername(),u.getDisplayName(),u.getRole(),u.getClassId(),u.getEnabled())).toList();
 }
 @PostMapping public UserView create(@Valid @RequestBody CreateUserRequest req){
  if(!List.of("ADMIN","TEACHER","STUDENT").contains(req.role()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"角色只能是 ADMIN、TEACHER 或 STUDENT");
  if(users.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>().eq(User::getUsername,req.username()))>0)
   throw new ResponseStatusException(HttpStatus.CONFLICT,"用户名已存在");
  User u=new User();u.setUsername(req.username());u.setPasswordHash(encoder.encode(req.password()));u.setDisplayName(req.displayName());u.setRole(req.role());u.setEnabled(true);
  users.insert(u);return new UserView(u.getId(),u.getUsername(),u.getDisplayName(),u.getRole(),u.getEnabled());
 }
}