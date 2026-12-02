package cn.zhixue.platform.security;
import cn.zhixue.platform.entity.User;
import cn.zhixue.platform.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwt; private final UserMapper users;
    public JwtAuthFilter(JwtService jwt,UserMapper users){this.jwt=jwt;this.users=users;}
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws ServletException,IOException {
        String h=req.getHeader("Authorization");
        if(h!=null&&h.startsWith("Bearer ")) try {
            String token=h.substring(7);
            String name=jwt.subject(token);
            int tokenVersion=jwt.tokenVersion(token);
            User u=users.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername,name));
            int currentVersion=u==null||u.getTokenVersion()==null?0:u.getTokenVersion();
            if(u!=null&&Boolean.TRUE.equals(u.getEnabled())&&tokenVersion==currentVersion) {
                UserPrincipal p=new UserPrincipal(u);
                SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(p,null,p.getAuthorities()));
                String path=req.getRequestURI();
                boolean passwordRoute=path.equals("/api/auth/me") || path.equals("/api/auth/change-password");
                if(p.isMustChangePassword() && !passwordRoute) {
                    res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"message\":\"首次登录请先修改初始密码\",\"code\":\"PASSWORD_CHANGE_REQUIRED\"}");
                    return;
                }
            }
        } catch(Exception ex){SecurityContextHolder.clearContext();}
        chain.doFilter(req,res);
    }
}
