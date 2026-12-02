package cn.zhixue.platform.controller;
import cn.zhixue.platform.dto.ApiDtos.*;
import cn.zhixue.platform.entity.User;
import cn.zhixue.platform.mapper.UserMapper;
import cn.zhixue.platform.security.*;
import cn.zhixue.platform.service.AuditService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/auth")
public class AuthController {
 public record PasswordChangeRequest(@NotBlank String oldPassword,@NotBlank @Size(min=12,max=128) String newPassword){}
 private final UserMapper users;private final PasswordEncoder encoder;private final JwtService jwt;private final AuditService audit;
 public AuthController(UserMapper users,PasswordEncoder encoder,JwtService jwt,AuditService audit){
  this.users=users;this.encoder=encoder;this.jwt=jwt;this.audit=audit;
 }
 @PostMapping("/login") public LoginResponse login(@Valid @RequestBody LoginRequest req){
  User u=users.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername,req.username()));
  if(u==null||!Boolean.TRUE.equals(u.getEnabled())||!encoder.matches(req.password(),u.getPasswordHash()))
   throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"用户名或密码错误");
  UserPrincipal p=new UserPrincipal(u);
  audit.record(p,"LOGIN_SUCCESS","AUTH","USER",u.getId(),"用户登录成功");
  return new LoginResponse(jwt.generate(p),u.getId(),u.getUsername(),u.getDisplayName(),u.getRole(),
    Boolean.TRUE.equals(u.getMustChangePassword()));
 }
 @GetMapping("/me") public LoginResponse me(@AuthenticationPrincipal UserPrincipal p){
  return new LoginResponse(null,p.getId(),p.getUsername(),p.getDisplayName(),p.getRole(),p.isMustChangePassword());
 }
 @PostMapping("/change-password") @Transactional
 public LoginResponse changePassword(@Valid @RequestBody PasswordChangeRequest req,@AuthenticationPrincipal UserPrincipal p){
  User u=users.selectById(p.getId());
  if(u==null||!encoder.matches(req.oldPassword(),u.getPasswordHash()))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"当前密码不正确");
  if(encoder.matches(req.newPassword(),u.getPasswordHash()))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"新密码不能与当前密码相同");
  u.setPasswordHash(encoder.encode(req.newPassword()));
  u.setMustChangePassword(false);
  u.setTokenVersion((u.getTokenVersion()==null?0:u.getTokenVersion())+1);
  users.updateById(u);
  UserPrincipal updated=new UserPrincipal(u);
  audit.record(updated,"PASSWORD_CHANGED","AUTH","USER",u.getId(),"用户修改了自己的登录密码");
  return new LoginResponse(jwt.generate(updated),u.getId(),u.getUsername(),u.getDisplayName(),u.getRole(),false);
 }
}
