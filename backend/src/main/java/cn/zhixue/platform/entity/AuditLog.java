package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data
@TableName("sys_audit_log")
public class AuditLog {
    @TableId(type=IdType.AUTO) private Long id;
    private Long actorUserId;
    private String actorUsername;
    private String action;
    private String module;
    private String targetType;
    private Long targetId;
    private String detail;
    private String ipAddress;
    private String userAgent;
    private LocalDateTime createdAt;
}
