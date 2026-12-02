package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data
@TableName("sys_user")
public class User {
    @TableId(type=IdType.AUTO) private Long id;
    private String username;
    private String passwordHash;
    private String displayName;
    private String role;
    private Boolean enabled;
    private Boolean mustChangePassword;
    private Integer tokenVersion;
    private Long classId;
    private LocalDateTime createdAt;
}
