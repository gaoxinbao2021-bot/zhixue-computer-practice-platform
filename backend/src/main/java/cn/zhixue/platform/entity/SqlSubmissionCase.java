package cn.zhixue.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sql_submission_case")
public class SqlSubmissionCase {
    @TableId(type = IdType.AUTO) private Long id;
    private Long submissionId;
    private Long testCaseId;
    private Integer sortNo;
    private String status;
    private Boolean passed;
    private Integer awardedScore;
    private String actualResultJson;
    private String errorMessage;
    private Long elapsedMs;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
