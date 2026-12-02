package cn.zhixue.platform.dto;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
public final class ApiDtos {
 private ApiDtos(){}
 public record LoginRequest(@NotBlank String username,@NotBlank String password){}
 public record LoginResponse(String token,Long userId,String username,String displayName,String role,boolean mustChangePassword){}
 public record CourseRequest(@NotBlank String code,@NotBlank String name,String description){}
 public record TagRequest(@NotBlank String name,String category,String color){}
 public record QuestionRequest(@NotNull Long courseId,@NotBlank String type,@NotBlank String title,String content,
   String optionsJson,String answerJson,String analysis,String difficulty,@Min(1) Integer defaultScore,List<Long> tagIds){}
 public record PaperItemRequest(@NotNull Long questionId,@NotNull @Min(1) Integer score){}
 public record PaperRequest(@NotBlank String title,@NotNull Long courseId,String description,@NotEmpty List<PaperItemRequest> items){}
 public record ExamRequest(@NotNull Long paperId,@NotBlank String title,@NotNull LocalDateTime startTime,
   @NotNull LocalDateTime endTime,@NotNull @Min(1) Integer durationMinutes,@Min(1) Integer maxAttempts,
   Boolean publishScores,Boolean shuffleQuestions,List<Long> classIds){}
 public record SubmitRequest(@NotNull Map<Long,String> answers){}
 public record GradeRequest(@NotNull Map<Long,Integer> scores,Map<Long,String> comments){}
 public record QuestionView(Long id,Long courseId,String type,String title,String content,String optionsJson,
   String difficulty,Integer defaultScore,List<Long> tagIds){}
 public record PaperQuestionView(Long id,Long questionId,Integer sortNo,Integer score,String type,String title,String content,String optionsJson){}
 public record ExamView(Long id,String title,LocalDateTime startTime,LocalDateTime endTime,Integer durationMinutes,String status){}
 public record ScoreView(Long attemptId,Long examId,Integer score,String status,LocalDateTime submittedAt){}
 public record StartAttemptView(Long attemptId,String status,Integer durationMinutes,List<PaperQuestionView> questions,Map<Long,String> savedAnswers){}
}