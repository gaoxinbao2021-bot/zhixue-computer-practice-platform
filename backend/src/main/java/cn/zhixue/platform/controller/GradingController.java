package cn.zhixue.platform.controller;
import cn.zhixue.platform.entity.*;
import cn.zhixue.platform.mapper.*;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.ExamAccessService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
@RestController @RequestMapping("/api")
@PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
public class GradingController {
 public record AnswerForGrading(Long answerId,Long paperQuestionId,String title,String type,String answerText,
  Integer maxScore,Integer currentScore,Boolean manualPending,String teacherComment){}
 private final ExamAttemptMapper attempts;private final ExamAnswerMapper answers;private final PaperQuestionMapper paperQuestions;
 private final ExamAccessService examAccess;
 public GradingController(ExamAttemptMapper attempts,ExamAnswerMapper answers,PaperQuestionMapper paperQuestions,ExamAccessService examAccess){
  this.attempts=attempts;this.answers=answers;this.paperQuestions=paperQuestions;this.examAccess=examAccess;
 }
 @GetMapping("/exams/{examId}/attempts")
 public List<ExamAttempt> attempts(@PathVariable Long examId,@AuthenticationPrincipal UserPrincipal user){
  examAccess.requireManageAccess(examId,user);
  return attempts.selectList(new LambdaQueryWrapper<ExamAttempt>().eq(ExamAttempt::getExamId,examId).orderByDesc(ExamAttempt::getId));
 }
 @GetMapping("/attempts/{attemptId}/answers")
 public List<AnswerForGrading> answers(@PathVariable Long attemptId,@AuthenticationPrincipal UserPrincipal user){
  ExamAttempt attempt=attempts.selectById(attemptId);
  if(attempt==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"答卷不存在");
  examAccess.requireManageAccess(attempt.getExamId(),user);
  List<ExamAnswer> list=answers.selectList(new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId,attemptId));
  List<AnswerForGrading> result=new ArrayList<>();
  for(ExamAnswer a:list){
   PaperQuestion q=paperQuestions.selectById(a.getPaperQuestionId());
   result.add(new AnswerForGrading(a.getId(),a.getPaperQuestionId(),q==null?"已删除题目":q.getSnapshotTitle(),
    q==null?"UNKNOWN":q.getSnapshotType(),a.getAnswerText(),q==null?0:q.getScore(),a.getScore(),a.getManualPending(),a.getTeacherComment()));
  }
  return result;
 }
}