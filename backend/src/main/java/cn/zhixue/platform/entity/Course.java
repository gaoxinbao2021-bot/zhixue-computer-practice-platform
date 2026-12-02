package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data
@TableName("course")
public class Course {
 @TableId(type=IdType.AUTO) private Long id;
 private String code; private String name; private String description; private Boolean enabled; private Long createdBy;
 private LocalDateTime createdAt;
}