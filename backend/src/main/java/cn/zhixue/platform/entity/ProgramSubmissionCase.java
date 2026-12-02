package cn.zhixue.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("program_submission_case")
public class ProgramSubmissionCase {
    @TableId(type = IdType.AUTO) private Long id;
    private Long submissionId;
    private Long testCaseId;
    private Integer sortNo;
    private String judgeToken;
    private String status;
    private Boolean passed;
    private Integer awardedScore;
    private String actualOutput;
    private String stderr;
    private String compileOutput;
    private Double executionTime;
    private Integer memoryKb;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
