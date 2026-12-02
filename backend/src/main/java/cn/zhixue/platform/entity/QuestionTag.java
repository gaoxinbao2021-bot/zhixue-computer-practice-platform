package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
@Data
@TableName("question_tag_relation")
public class QuestionTag {
 @TableId(type=IdType.AUTO) private Long id;
 private Long questionId; private Long tagId;
}