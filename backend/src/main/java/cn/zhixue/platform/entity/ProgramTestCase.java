package cn.zhixue.platform.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("program_test_case")
public class ProgramTestCase {
    @TableId(type = IdType.AUTO) private Long id;
    private Long questionId;
    private Integer sortNo;
    private String inputText;
    private String expectedOutput;
    private Integer weight;
    private Boolean hidden;
    private LocalDateTime createdAt;
}
