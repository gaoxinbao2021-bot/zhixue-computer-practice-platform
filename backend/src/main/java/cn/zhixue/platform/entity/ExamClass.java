package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
@Data
@TableName("exam_class")
public class ExamClass {
 @TableId(type=IdType.AUTO) private Long id;
 private Long examId; private Long classId;
}