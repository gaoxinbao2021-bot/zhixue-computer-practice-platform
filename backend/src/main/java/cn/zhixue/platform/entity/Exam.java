package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data
@TableName("exam")
public class Exam {
 @TableId(type=IdType.AUTO) private Long id;
 private Long paperId; private String title; private LocalDateTime startTime; private LocalDateTime endTime;
 private Integer durationMinutes; private Integer maxAttempts; private Boolean publishScores; private Boolean shuffleQuestions;
 private String status; private Long createdBy; private LocalDateTime createdAt;
}