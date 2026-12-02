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
            String name=jwt.subject(h.substring(7));
            User u=users.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername,name));
            if(u!=null&&Boolean.TRUE.equals(u.getEnabled())) {
                UserPrincipal p=new UserPrincipal(u);
                SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(p,null,p.getAuthorities()));
            }
        } catch(Exception ex){SecurityContextHolder.clearContext();}
        chain.doFilter(req,res);
    }
}