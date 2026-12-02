package cn.zhixue.platform.config;
import cn.zhixue.platform.entity.User;
import cn.zhixue.platform.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
@Component
public class BootstrapAdmin implements CommandLineRunner {
 private final UserMapper users; private final PasswordEncoder encoder;
 @Value("${app.bootstrap.admin-username:}") private String username;
 @Value("${app.bootstrap.admin-password:}") private String password;
 @Value("${app.bootstrap.admin-display-name:系统管理员}") private String displayName;
 public BootstrapAdmin(UserMapper users,PasswordEncoder encoder){this.users=users;this.encoder=encoder;}
 @Override public void run(String... args){
  if(username==null||username.isBlank()||password==null||password.length()<12){
   System.out.println("Bootstrap admin skipped: configure BOOTSTRAP_ADMIN_USERNAME and a 12+ character BOOTSTRAP_ADMIN_PASSWORD."); return;
  }
  if(users.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername,username))>0)return;
  User u=new User();u.setUsername(username);u.setPasswordHash(encoder.encode(password));u.setDisplayName(displayName);
  u.setRole("ADMIN");u.setEnabled(true);u.setMustChangePassword(true);users.insert(u);
  System.out.println("Bootstrap administrator created: "+username);
 }
}