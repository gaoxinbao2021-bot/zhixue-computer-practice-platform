package cn.zhixue.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

@Data
@TableName("exam_sql_test_case")
public class ExamSqlTestCase {
    @TableId(type = IdType.AUTO) private Long id;
    private Long paperQuestionId;
    private Integer sortNo;
    private String setupSql;
    private String validationSql;
    private String expectedResultJson;
    private Integer weight;
    private Boolean hidden;
}
