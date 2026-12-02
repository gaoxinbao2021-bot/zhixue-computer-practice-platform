package cn.zhixue.platform.controller;
import cn.zhixue.platform.dto.ApiDtos.*;
import cn.zhixue.platform.entity.User;
import cn.zhixue.platform.mapper.UserMapper;
import cn.zhixue.platform.security.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController @RequestMapping("/api/auth")
public class AuthController {
 private final UserMapper users;private final PasswordEncoder encoder;private final JwtService jwt;
 public AuthController(UserMapper users,PasswordEncoder encoder,JwtService jwt){this.users=users;this.encoder=encoder;this.jwt=jwt;}
 @PostMapping("/login") public LoginResponse login(@Valid @RequestBody LoginRequest req){
  User u=users.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername,req.username()));
  if(u==null||!Boolean.TRUE.equals(u.getEnabled())||!encoder.matches(req.password(),u.getPasswordHash()))
   throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"用户名或密码错误");
  UserPrincipal p=new UserPrincipal(u);
  return new LoginResponse(jwt.generate(p),u.getId(),u.getUsername(),u.getDisplayName(),u.getRole());
 }
 @GetMapping("/me") public LoginResponse me(@AuthenticationPrincipal UserPrincipal p){
  return new LoginResponse(null,p.getId(),p.getUsername(),p.getDisplayName(),p.getRole());
 }
}