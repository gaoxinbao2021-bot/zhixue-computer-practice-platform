package cn.zhixue.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("program_submission")
public class ProgramSubmission {
    @TableId(type = IdType.AUTO) private Long id;
    private Long attemptId;
    private Long paperQuestionId;
    private Long userId;
    private String language;
    private String sourceCode;
    private String status;
    private Integer score;
    private Integer maxScore;
    private Integer passedCases;
    private Integer totalCases;
    private String leaseOwner; private LocalDateTime leaseUntil; private Integer evaluationAttempts; private String lastError; private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
