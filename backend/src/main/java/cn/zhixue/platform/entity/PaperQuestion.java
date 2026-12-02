package cn.zhixue.platform.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
@Data
@TableName("exam_paper_question")
public class PaperQuestion {
 @TableId(type=IdType.AUTO) private Long id;
 private Long paperId; private Long questionId; private Integer sortNo; private Integer score;
 private String snapshotType; private String snapshotTitle; private String snapshotContent;
 private String snapshotOptionsJson; private String snapshotAnswerJson; private String snapshotAnalysis;
}