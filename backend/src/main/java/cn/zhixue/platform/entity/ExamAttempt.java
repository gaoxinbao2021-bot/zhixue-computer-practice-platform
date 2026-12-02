package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data
@TableName("exam_attempt")
public class ExamAttempt {
 @TableId(type=IdType.AUTO) private Long id;
 private Long examId; private Long userId; private LocalDateTime startedAt; private LocalDateTime submittedAt;
 private String status; private Integer objectiveScore; private Integer finalScore;
}