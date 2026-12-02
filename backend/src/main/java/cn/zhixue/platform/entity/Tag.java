package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
@Data
@TableName("question_tag")
public class Tag {
 @TableId(type=IdType.AUTO) private Long id;
 private String name; private String category; private String color; private Boolean enabled;
}