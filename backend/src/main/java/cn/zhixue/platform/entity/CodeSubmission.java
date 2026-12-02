package cn.zhixue.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("code_submission")
public class CodeSubmission {
    @TableId(type=IdType.AUTO) private Long id;
    private Long userId;
    private String language;
    private String sourceCode;
    private String stdin;
    private String judgeToken;
    private String status;
    private String resultJson;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}