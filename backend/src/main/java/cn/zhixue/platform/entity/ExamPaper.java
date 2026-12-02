package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data
@TableName("exam_paper")
public class ExamPaper {
 @TableId(type=IdType.AUTO) private Long id;
 private String title; private Long courseId; private String description; private Integer totalScore; private String status;
 private Long createdBy; private LocalDateTime createdAt;
}