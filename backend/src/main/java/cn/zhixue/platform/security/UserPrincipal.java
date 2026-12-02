package cn.zhixue.platform.security;
import cn.zhixue.platform.entity.User;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.Collection;
import java.util.List;
@Getter
public class UserPrincipal implements UserDetails {
    private final Long id;
    private final String username;
    private final String password;
    private final String role;
    private final String displayName;
    private final Long classId;
    private final boolean enabled;
    private final boolean mustChangePassword;
    private final int tokenVersion;
    public UserPrincipal(User user) {
        id=user.getId(); username=user.getUsername(); password=user.getPasswordHash();
        role=user.getRole(); displayName=user.getDisplayName(); classId=user.getClassId();
        enabled=Boolean.TRUE.equals(user.getEnabled());
        mustChangePassword=Boolean.TRUE.equals(user.getMustChangePassword());
        tokenVersion=user.getTokenVersion()==null?0:user.getTokenVersion();
    }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_"+role));
    }
    @Override public String getPassword(){return password;}
    @Override public String getUsername(){return username;}
    @Override public boolean isAccountNonExpired(){return true;}
    @Override public boolean isAccountNonLocked(){return true;}
    @Override public boolean isCredentialsNonExpired(){return true;}
    @Override public boolean isEnabled(){return enabled;}
}
