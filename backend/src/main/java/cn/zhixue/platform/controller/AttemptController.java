package cn.zhixue.platform.controller;

import cn.zhixue.platform.dto.ApiDtos.*;
import cn.zhixue.platform.entity.*;
import cn.zhixue.platform.mapper.*;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.ObjectiveAnswerMatcher;
import cn.zhixue.platform.service.ExamAccessService;
import cn.zhixue.platform.service.AuditService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api")
public class AttemptController {
 private final ExamMapper exams;
 private final ExamAttemptMapper attempts;
 private final ExamPaperMapper papers;
 private final PaperQuestionMapper paperQuestions;
 private final ExamAnswerMapper answers;
 private final ExamClassMapper examClasses;
 private final ObjectiveAnswerMatcher answerMatcher;
 private final ExamAccessService examAccess;
 private final ProgramSubmissionMapper programSubmissions;
 private final SqlSubmissionMapper sqlSubmissions;
 private final CommandSubmissionMapper commandSubmissions;
 private final AuditService audit;

 public AttemptController(ExamMapper exams,ExamAttemptMapper attempts,ExamPaperMapper papers,
   PaperQuestionMapper paperQuestions,ExamAnswerMapper answers,ExamClassMapper examClasses,ObjectiveAnswerMatcher answerMatcher,ExamAccessService examAccess,ProgramSubmissionMapper programSubmissions,SqlSubmissionMapper sqlSubmissions,CommandSubmissionMapper commandSubmissions,AuditService audit){
  this.exams=exams;this.attempts=attempts;this.papers=papers;this.paperQuestions=paperQuestions;
  this.answers=answers;this.examClasses=examClasses;this.answerMatcher=answerMatcher;this.examAccess=examAccess;this.programSubmissions=programSubmissions;this.sqlSubmissions=sqlSubmissions;this.commandSubmissions=commandSubmissions;this.audit=audit;
 }

 @PostMapping("/exams/{examId}/start")
 @PreAuthorize("hasRole('STUDENT')")
 @Transactional
 public StartAttemptView start(@PathVariable Long examId,@AuthenticationPrincipal UserPrincipal user){
  Exam exam=requireExam(examId);
  List<ExamClass> scopes=examClasses.selectList(new LambdaQueryWrapper<ExamClass>().eq(ExamClass::getExamId,examId));
  if(!scopes.isEmpty()&&(user.getClassId()==null||scopes.stream().noneMatch(s->s.getClassId().equals(user.getClassId()))))
   throw new ResponseStatusException(HttpStatus.FORBIDDEN,"本场考试不属于你的班级");
  LocalDateTime now=LocalDateTime.now();
  if(now.isBefore(exam.getStartTime())||now.isAfter(exam.getEndTime()))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"当前不在考试时间内");
  List<ExamAttempt> prior=attempts.selectList(new LambdaQueryWrapper<ExamAttempt>()
   .eq(ExamAttempt::getExamId,examId).eq(ExamAttempt::getUserId,user.getId()).orderByDesc(ExamAttempt::getId));
  Optional<ExamAttempt> active=prior.stream().filter(a->"IN_PROGRESS".equals(a.getStatus())).findFirst();
  ExamAttempt attempt;
  if(active.isPresent()) attempt=active.get();
  else {
   if(prior.size()>=exam.getMaxAttempts())throw new ResponseStatusException(HttpStatus.FORBIDDEN,"已达到考试次数上限");
   attempt=new ExamAttempt();attempt.setExamId(examId);attempt.setUserId(user.getId());attempt.setStartedAt(now);
   attempt.setStatus("IN_PROGRESS");attempt.setObjectiveScore(0);attempt.setFinalScore(0);attempts.insert(attempt);
  }
  Map<Long,String> savedAnswers=new HashMap<>();
  for(ExamAnswer saved:answers.selectList(new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId,attempt.getId()))){
   if(saved.getAnswerText()!=null)savedAnswers.put(saved.getPaperQuestionId(),saved.getAnswerText());
  }
  return new StartAttemptView(attempt.getId(),attempt.getStatus(),exam.getDurationMinutes(),studentQuestions(exam),savedAnswers);
 }

 @PostMapping("/exams/{examId}/save")
 @PreAuthorize("hasRole('STUDENT')")
 @Transactional
 public Map<String,Object> save(@PathVariable Long examId,@Valid @RequestBody SubmitRequest req,@AuthenticationPrincipal UserPrincipal user){
  Exam exam=requireExam(examId);
  ExamAttempt attempt=activeAttempt(examId,user.getId());
  ensureWithinTime(attempt,exam);
  Map<Long,PaperQuestion> byId=new HashMap<>();
  for(PaperQuestion pq:studentPaperQuestions(exam))byId.put(pq.getId(),pq);
  for(var entry:req.answers().entrySet()){
   if(!byId.containsKey(entry.getKey()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"包含不属于本试卷的题目");
   persistAnswer(attempt.getId(),entry.getKey(),entry.getValue(),null,null);
  }
  return Map.of("saved",true,"savedCount",req.answers().size());
 }

 @PostMapping("/exams/{examId}/submit")
 @PreAuthorize("hasRole('STUDENT')")
 @Transactional
 public ScoreView submit(@PathVariable Long examId,@Valid @RequestBody SubmitRequest req,@AuthenticationPrincipal UserPrincipal user){
  Exam exam=requireExam(examId);
  ExamAttempt attempt=activeAttempt(examId,user.getId());
  ensureWithinTime(attempt,exam);
  List<PaperQuestion> questions=studentPaperQuestions(exam);
  Map<Long,PaperQuestion> byId=new HashMap<>();
  for(PaperQuestion q:questions)byId.put(q.getId(),q);
  for(Long questionId:req.answers().keySet()){
   if(!byId.containsKey(questionId))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"提交中包含非本试卷题目");
  }
  int objective=0;boolean manualPending=false;
  for(PaperQuestion q:questions){
   String given=req.answers().get(q.getId());
   if(given==null){
    ExamAnswer saved=answers.selectOne(new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId,attempt.getId()).eq(ExamAnswer::getPaperQuestionId,q.getId()));
    given=saved==null?null:saved.getAnswerText();
   }
   boolean auto=answerMatcher.isObjective(q.getSnapshotType());
   boolean correct=auto&&answerMatcher.matches(given,q.getSnapshotAnswerJson(),q.getSnapshotType());
   int score=correct?q.getScore():0;
   if("PROGRAM".equals(q.getSnapshotType())){
    ProgramSubmission latest=programSubmissions.selectOne(new LambdaQueryWrapper<ProgramSubmission>()
     .eq(ProgramSubmission::getAttemptId,attempt.getId()).eq(ProgramSubmission::getPaperQuestionId,q.getId())
     .orderByDesc(ProgramSubmission::getId).last("LIMIT 1"));
    boolean evaluating=latest!=null && !Set.of("GRADED","FAILED").contains(latest.getStatus());
    score=latest==null||evaluating?0:(latest.getScore()==null?0:latest.getScore());
    persistAnswer(attempt.getId(),q.getId(),given,score,null);
    ExamAnswer programAnswer=answers.selectOne(new LambdaQueryWrapper<ExamAnswer>()
     .eq(ExamAnswer::getAttemptId,attempt.getId()).eq(ExamAnswer::getPaperQuestionId,q.getId()));
    if(programAnswer!=null){programAnswer.setManualPending(evaluating);answers.updateById(programAnswer);}
    if(evaluating)manualPending=true;
    objective+=score;
   }else if("SQL".equals(q.getSnapshotType())){
    SqlSubmission latest=sqlSubmissions.selectOne(new LambdaQueryWrapper<SqlSubmission>().eq(SqlSubmission::getAttemptId,attempt.getId()).eq(SqlSubmission::getPaperQuestionId,q.getId()).orderByDesc(SqlSubmission::getId).last("LIMIT 1"));
    boolean evaluating=latest!=null&&!Set.of("GRADED","FAILED").contains(latest.getStatus());score=latest==null||evaluating?0:(latest.getScore()==null?0:latest.getScore());persistAnswer(attempt.getId(),q.getId(),given,score,null);
    ExamAnswer sqlAnswer=answers.selectOne(new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId,attempt.getId()).eq(ExamAnswer::getPaperQuestionId,q.getId()));if(sqlAnswer!=null){sqlAnswer.setManualPending(evaluating);answers.updateById(sqlAnswer);}if(evaluating)manualPending=true;objective+=score;
   }else if("COMMAND".equals(q.getSnapshotType())){
    CommandSubmission latest=commandSubmissions.selectOne(new LambdaQueryWrapper<CommandSubmission>().eq(CommandSubmission::getAttemptId,attempt.getId()).eq(CommandSubmission::getPaperQuestionId,q.getId()).orderByDesc(CommandSubmission::getId).last("LIMIT 1"));
    boolean evaluating=latest!=null&&!Set.of("GRADED","FAILED").contains(latest.getStatus());score=latest==null||evaluating?0:(latest.getScore()==null?0:latest.getScore());persistAnswer(attempt.getId(),q.getId(),given,score,null);
    ExamAnswer commandAnswer=answers.selectOne(new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId,attempt.getId()).eq(ExamAnswer::getPaperQuestionId,q.getId()));if(commandAnswer!=null){commandAnswer.setManualPending(evaluating);answers.updateById(commandAnswer);}if(evaluating)manualPending=true;objective+=score;
   }else{
    persistAnswer(attempt.getId(),q.getId(),given,auto?score:0,auto?correct:null);
    if(auto)objective+=score;else manualPending=true;
   }
  }
  attempt.setObjectiveScore(objective);attempt.setFinalScore(objective);attempt.setSubmittedAt(LocalDateTime.now());
  attempt.setStatus(manualPending?"PENDING_REVIEW":"GRADED");attempts.updateById(attempt);
  audit.record(user,"EXAM_SUBMITTED","EXAM","ATTEMPT",attempt.getId(),"学生交卷，examId="+examId+"，status="+attempt.getStatus());
  return new ScoreView(attempt.getId(),examId,objective,attempt.getStatus(),attempt.getSubmittedAt());
 }

 @PostMapping("/attempts/{attemptId}/grade")
 @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 @Transactional
 public ScoreView grade(@PathVariable Long attemptId,@Valid @RequestBody GradeRequest req,
   @AuthenticationPrincipal UserPrincipal user){
  ExamAttempt attempt=attempts.selectById(attemptId);
  if(attempt==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"答卷不存在");
  examAccess.requireManageAccess(attempt.getExamId(),user);
  List<ExamAnswer> list=answers.selectList(new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId,attemptId));
  int total=0;
  for(ExamAnswer answer:list){
   if(Boolean.TRUE.equals(answer.getManualPending())){
    PaperQuestion pq=paperQuestions.selectById(answer.getPaperQuestionId());
    // Program, SQL and command answers are finalized by their async evaluation workers.
    if(pq!=null && ("PROGRAM".equals(pq.getSnapshotType()) || "SQL".equals(pq.getSnapshotType()) || "COMMAND".equals(pq.getSnapshotType())))continue;
    Integer score=req.scores().get(answer.getId());
    if(score==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"缺少主观题评分，answerId="+answer.getId());
    if(pq==null || score<0||score>pq.getScore())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"评分超出题目分值");
    answer.setScore(score);answer.setManualPending(false);
    if(req.comments()!=null)answer.setTeacherComment(req.comments().get(answer.getId()));
    answers.updateById(answer);
   }
   total+=answer.getScore()==null?0:answer.getScore();
  }
  long remain=answers.selectCount(new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId,attemptId).eq(ExamAnswer::getManualPending,true));
  if(remain==0){attempt.setFinalScore(total);attempt.setStatus("GRADED");attempts.updateById(attempt);}
  audit.record(user,"MANUAL_GRADING_COMPLETED","GRADING","ATTEMPT",attempt.getId(),"教师完成阅卷，finalScore="+total+"，status="+attempt.getStatus());
  return new ScoreView(attempt.getId(),attempt.getExamId(),total,attempt.getStatus(),attempt.getSubmittedAt());
 }

 @PostMapping("/exams/{examId}/publish-scores")
 @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 @Transactional
 public Exam publishScores(@PathVariable Long examId,@AuthenticationPrincipal UserPrincipal user){
  Exam exam=requireExam(examId);
  examAccess.requireManageAccess(examId,user);
  if(LocalDateTime.now().isBefore(exam.getEndTime()))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"考试尚未结束，暂不能公布正式成绩");
  long pending=attempts.selectCount(new LambdaQueryWrapper<ExamAttempt>().eq(ExamAttempt::getExamId,examId).eq(ExamAttempt::getStatus,"PENDING_REVIEW"));
  long active=attempts.selectCount(new LambdaQueryWrapper<ExamAttempt>().eq(ExamAttempt::getExamId,examId).eq(ExamAttempt::getStatus,"IN_PROGRESS"));
  if(pending>0||active>0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"仍有未完成或待人工阅卷答卷");
  exam.setPublishScores(true);exams.updateById(exam);
  audit.record(user,"EXAM_SCORES_PUBLISHED","GRADING","EXAM",examId,"公布考试成绩");
  return exam;
 }

 @GetMapping("/exams/{examId}/my-result")
 @PreAuthorize("hasRole('STUDENT')")
 public ScoreView myResult(@PathVariable Long examId,@AuthenticationPrincipal UserPrincipal user){
  Exam exam=requireExam(examId);
  if(!Boolean.TRUE.equals(exam.getPublishScores()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"成绩尚未公布");
  ExamAttempt attempt=attempts.selectOne(new LambdaQueryWrapper<ExamAttempt>().eq(ExamAttempt::getExamId,examId)
   .eq(ExamAttempt::getUserId,user.getId()).orderByDesc(ExamAttempt::getId).last("LIMIT 1"));
  if(attempt==null||!"GRADED".equals(attempt.getStatus()))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"成绩尚未生成");
  return new ScoreView(attempt.getId(),examId,attempt.getFinalScore(),attempt.getStatus(),attempt.getSubmittedAt());
 }

 @GetMapping("/exams/{examId}/analysis")
 @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public Map<String,Object> analysis(@PathVariable Long examId,@AuthenticationPrincipal UserPrincipal user){
  requireExam(examId);
  examAccess.requireManageAccess(examId,user);
  List<ExamAttempt> list=attempts.selectList(new LambdaQueryWrapper<ExamAttempt>().eq(ExamAttempt::getExamId,examId).eq(ExamAttempt::getStatus,"GRADED"));
  if(list.isEmpty())return Map.of("participants",0,"average",0,"highest",0,"lowest",0,"passCount",0,"passRate",0,"scoreBands",Map.of());
  int sum=list.stream().mapToInt(a->a.getFinalScore()==null?0:a.getFinalScore()).sum();
  int highest=list.stream().mapToInt(ExamAttempt::getFinalScore).max().orElse(0);
  int lowest=list.stream().mapToInt(ExamAttempt::getFinalScore).min().orElse(0);
  long passCount=list.stream().filter(a->a.getFinalScore()!=null&&a.getFinalScore()>=60).count();
  Map<String,Long> bands=new LinkedHashMap<>();
  bands.put("90-100",list.stream().filter(a->a.getFinalScore()!=null&&a.getFinalScore()>=90).count());
  bands.put("80-89",list.stream().filter(a->a.getFinalScore()!=null&&a.getFinalScore()>=80&&a.getFinalScore()<90).count());
  bands.put("70-79",list.stream().filter(a->a.getFinalScore()!=null&&a.getFinalScore()>=70&&a.getFinalScore()<80).count());
  bands.put("60-69",list.stream().filter(a->a.getFinalScore()!=null&&a.getFinalScore()>=60&&a.getFinalScore()<70).count());
  bands.put("60以下",list.stream().filter(a->a.getFinalScore()<60).count());
  return Map.of("participants",list.size(),"average",Math.round(sum*100.0/list.size())/100.0,
   "highest",highest,"lowest",lowest,"passCount",passCount,
   "passRate",Math.round(passCount*10000.0/list.size())/100.0,"scoreBands",bands);
 }

 private Exam requireExam(Long id){
  Exam exam=exams.selectById(id);if(exam==null||!"PUBLISHED".equals(exam.getStatus()))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"考试不存在");
  return exam;
 }
 private ExamAttempt activeAttempt(Long examId,Long userId){
  ExamAttempt a=attempts.selectOne(new LambdaQueryWrapper<ExamAttempt>().eq(ExamAttempt::getExamId,examId)
   .eq(ExamAttempt::getUserId,userId).eq(ExamAttempt::getStatus,"IN_PROGRESS").orderByDesc(ExamAttempt::getId).last("LIMIT 1"));
  if(a==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"没有进行中的考试");
  return a;
 }
 private void ensureWithinTime(ExamAttempt attempt,Exam exam){
  LocalDateTime now=LocalDateTime.now();
  if(now.isAfter(attempt.getStartedAt().plusMinutes(exam.getDurationMinutes()).plusSeconds(30))||now.isAfter(exam.getEndTime().plusSeconds(30)))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"考试时间已结束");
 }
 private List<PaperQuestion> studentPaperQuestions(Exam exam){
  List<PaperQuestion> qs=paperQuestions.selectList(new LambdaQueryWrapper<PaperQuestion>().eq(PaperQuestion::getPaperId,exam.getPaperId()).orderByAsc(PaperQuestion::getSortNo));
  // Keep order stable for resume/autosave until per-attempt randomized ordering is persisted.
  return qs;
 }
 private List<PaperQuestionView> studentQuestions(Exam exam){
  return studentPaperQuestions(exam).stream().map(q->new PaperQuestionView(q.getId(),q.getQuestionId(),q.getSortNo(),q.getScore(),
   q.getSnapshotType(),q.getSnapshotTitle(),q.getSnapshotContent(),q.getSnapshotOptionsJson())).toList();
 }
 private void persistAnswer(Long attemptId,Long paperQuestionId,String text,Integer score,Boolean correct){
  ExamAnswer answer=answers.selectOne(new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId,attemptId).eq(ExamAnswer::getPaperQuestionId,paperQuestionId));
  if(answer==null){answer=new ExamAnswer();answer.setAttemptId(attemptId);answer.setPaperQuestionId(paperQuestionId);}
  answer.setAnswerText(text);
  if(score!=null)answer.setScore(score);
  if(correct!=null)answer.setCorrect(correct);
  PaperQuestion q=paperQuestions.selectById(paperQuestionId);
  if(q!=null)answer.setManualPending(!answerMatcher.isObjective(q.getSnapshotType()) && !"PROGRAM".equals(q.getSnapshotType()));
  if(answer.getId()==null)answers.insert(answer);else answers.updateById(answer);
 }
}
