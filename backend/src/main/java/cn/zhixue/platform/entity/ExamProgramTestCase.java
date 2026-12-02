package cn.zhixue.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

@Data
@TableName("exam_program_test_case")
public class ExamProgramTestCase {
    @TableId(type = IdType.AUTO) private Long id;
    private Long paperQuestionId;
    private Integer sortNo;
    private String inputText;
    private String expectedOutput;
    private Integer weight;
    private Boolean hidden;
}
