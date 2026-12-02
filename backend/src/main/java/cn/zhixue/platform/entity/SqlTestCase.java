package cn.zhixue.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sql_test_case")
public class SqlTestCase {
    @TableId(type = IdType.AUTO) private Long id;
    private Long questionId;
    private Integer sortNo;
    private String setupSql;
    private String validationSql;
    private String expectedResultJson;
    private Integer weight;
    private Boolean hidden;
    private LocalDateTime createdAt;
}
