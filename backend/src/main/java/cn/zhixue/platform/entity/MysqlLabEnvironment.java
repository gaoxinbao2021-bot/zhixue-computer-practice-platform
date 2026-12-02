package cn.zhixue.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("mysql_lab_environment")
public class MysqlLabEnvironment {
    @TableId(type=IdType.AUTO) private Long id;
    private Long userId;
    private String sessionKey;
    private String schemaName;
    private String dbUsername;
    private String dataset;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime lastActiveAt;
}