package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;
@Data
@TableName("question")
public class Question {
 @TableId(type=IdType.AUTO) private Long id;
 private Long courseId; private String type; private String title; private String content;
 private String optionsJson; private String answerJson; private String analysis; private String difficulty;
 private Integer defaultScore; private String status; private Long createdBy; private LocalDateTime createdAt; private LocalDateTime updatedAt;
}