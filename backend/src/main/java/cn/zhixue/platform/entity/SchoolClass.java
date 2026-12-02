package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data
@TableName("school_class")
public class SchoolClass {
 @TableId(type=IdType.AUTO) private Long id;
 private String classCode; private String className; private String gradeName; private Boolean enabled; private Long createdBy; private LocalDateTime createdAt;
}