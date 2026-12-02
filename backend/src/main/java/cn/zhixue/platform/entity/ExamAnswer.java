package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
@Data
@TableName("exam_student_answer")
public class ExamAnswer {
 @TableId(type=IdType.AUTO) private Long id;
 private Long attemptId; private Long paperQuestionId; private String answerText; private Integer score;
 private Boolean correct; private Boolean manualPending; private String teacherComment;
}