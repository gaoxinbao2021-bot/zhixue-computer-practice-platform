package cn.zhixue.platform.service;
import cn.zhixue.platform.config.CommandEvaluationProperties;import cn.zhixue.platform.dto.CommandDtos.*;import cn.zhixue.platform.entity.*;import cn.zhixue.platform.mapper.*;import cn.zhixue.platform.security.UserPrincipal;import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;import org.springframework.http.HttpStatus;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;import org.springframework.web.server.ResponseStatusException;import java.time.LocalDateTime;import java.util.*;
@Service public class CommandEvaluationService {
private static final Set<String> DONE=Set.of("GRADED","FAILED");private final CommandEvaluationProperties limits;private final CommandRunnerClient runner;private final ExamCommandTestCaseMapper testCases;private final CommandSubmissionMapper submissions;private final CommandSubmissionCaseMapper submissionCases;private final ExamAttemptMapper attempts;private final ExamMapper exams;private final PaperQuestionMapper paperQuestions;private final ExamAnswerMapper answers;private final ExamAccessService examAccess;
public CommandEvaluationService(CommandEvaluationProperties l,CommandRunnerClient r,ExamCommandTestCaseMapper tc,CommandSubmissionMapper sm,CommandSubmissionCaseMapper sc,ExamAttemptMapper a,ExamMapper e,PaperQuestionMapper pq,ExamAnswerMapper ea,ExamAccessService access){limits=l;runner=r;testCases=tc;submissions=sm;submissionCases=sc;attempts=a;exams=e;paperQuestions=pq;answers=ea;examAccess=access;}
@Transactional public CommandSubmissionView submit(Long attemptId,CommandSubmissionRequest req,UserPrincipal user){ExamAttempt a=attempts.selectById(attemptId);if(a==null||!Objects.equals(a.getUserId(),user.getId()))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"答卷不存在");if(!"IN_PROGRESS".equals(a.getStatus()))throw new ResponseStatusException(HttpStatus.CONFLICT,"答卷已提交");Exam exam=exams.selectById(a.getExamId());if(exam==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"考试不存在");ensureTime(a,exam);
PaperQuestion q=paperQuestions.selectById(req.paperQuestionId());if(q==null||!"COMMAND".equals(q.getSnapshotType())||!Objects.equals(q.getPaperId(),exam.getPaperId()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"不是本场考试中的命令题");if(req.sourceCommand().length()>limits.getMaxSourceChars())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"命令脚本过长");
List<ExamCommandTestCase> list=testCases.selectList(new LambdaQueryWrapper<ExamCommandTestCase>().eq(ExamCommandTestCase::getPaperQuestionId,q.getId()).orderByAsc(ExamCommandTestCase::getSortNo));if(list.isEmpty())throw new ResponseStatusException(HttpStatus.CONFLICT,"命令题没有测试点");
if(list.stream().anyMatch(t->!runner.available(t)))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"该命令题所需的独立运行节点未配置");if(list.size()>limits.getMaxCases())throw new ResponseStatusException(HttpStatus.CONFLICT,"测试点超过系统限制");if(list.stream().anyMatch(t->t.getTimeoutSeconds()==null||t.getTimeoutSeconds()>limits.getMaxTimeoutSeconds()))throw new ResponseStatusException(HttpStatus.CONFLICT,"测试点时限超过系统限制");
LocalDateTime now=LocalDateTime.now();CommandSubmission sub=new CommandSubmission();sub.setAttemptId(attemptId);sub.setPaperQuestionId(q.getId());sub.setUserId(user.getId());sub.setSourceCommand(req.sourceCommand());sub.setStatus("QUEUED");sub.setScore(0);sub.setMaxScore(q.getScore());sub.setPassedCases(0);sub.setTotalCases(list.size());sub.setCreatedAt(now);sub.setUpdatedAt(now);submissions.insert(sub);savePending(attemptId,q.getId(),req.sourceCommand());
for(ExamCommandTestCase t:list){CommandSubmissionCase r=new CommandSubmissionCase();r.setSubmissionId(sub.getId());r.setTestCaseId(t.getId());r.setSortNo(t.getSortNo());r.setStatus("QUEUED");r.setPassed(false);r.setAwardedScore(0);r.setCreatedAt(now);r.setUpdatedAt(now);submissionCases.insert(r);}return view(sub);}
public CommandSubmissionView latestForStudent(Long aid,Long qid,UserPrincipal user){ExamAttempt a=attempts.selectById(aid);if(a==null||!Objects.equals(a.getUserId(),user.getId()))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"答卷不存在");PaperQuestion q=paperQuestions.selectById(qid);Exam e=exams.selectById(a.getExamId());if(q==null||e==null||!"COMMAND".equals(q.getSnapshotType())||!Objects.equals(q.getPaperId(),e.getPaperId()))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"命令题不存在");CommandSubmission x=latest(aid,qid);return x==null?null:view(x);}
public CommandSubmissionView detail(Long id,UserPrincipal u){CommandSubmission x=submissions.selectById(id);if(x==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"命令提交不存在");if("STUDENT".equals(u.getRole())){if(!Objects.equals(x.getUserId(),u.getId()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"无权查看");}else{ExamAttempt a=attempts.selectById(x.getAttemptId());if(a==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"答卷不存在");examAccess.requireManageAccess(a.getExamId(),u);}return view(x);}
public List<Map<String,Object>> cases(Long id,UserPrincipal u){CommandSubmission x=submissions.selectById(id);if(x==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"提交不存在");ExamAttempt a=attempts.selectById(x.getAttemptId());if(a==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"答卷不存在");examAccess.requireManageAccess(a.getExamId(),u);List<Map<String,Object>> out=new ArrayList<>();for(CommandSubmissionCase r:submissionCases.selectList(new LambdaQueryWrapper<CommandSubmissionCase>().eq(CommandSubmissionCase::getSubmissionId,id).orderByAsc(CommandSubmissionCase::getSortNo))){ExamCommandTestCase t=testCases.selectById(r.getTestCaseId());Map<String,Object> m=new LinkedHashMap<>();m.put("sortNo",r.getSortNo());m.put("status",r.getStatus());m.put("passed",r.getPassed());m.put("actualOutput",r.getActualOutput());m.put("stderr",r.getStderr());m.put("errorMessage",r.getErrorMessage());m.put("elapsedMs",r.getElapsedMs());m.put("shell",t==null?null:t.getShell());m.put("expectedOutput",t==null?null:t.getExpectedOutput());m.put("hidden",t==null||Boolean.TRUE.equals(t.getHidden()));out.add(m);}return out;}
private final String queueWorkerId = UUID.randomUUID().toString();

public void processPendingSubmissions() {
 if (submissions.claimNext(queueWorkerId, 300) == 0) return;
 CommandSubmission sub = submissions.findClaimed(queueWorkerId);
 if (sub == null) return;
 try {
  processClaimedSubmission(sub);
  submissions.releaseLease(sub.getId(), queueWorkerId);
 } catch (RuntimeException ex) {
  submissions.recordQueueError(sub.getId(), queueWorkerId,
      "Command evaluation worker interrupted; task will be reclaimed after lease expiry");
 }
}

private void processClaimedSubmission(CommandSubmission sub) {
 List<CommandSubmissionCase> runs = submissionCases.selectList(new LambdaQueryWrapper<CommandSubmissionCase>()
  .eq(CommandSubmissionCase::getSubmissionId, sub.getId())
  .in(CommandSubmissionCase::getStatus, List.of("QUEUED", "PROCESSING"))
  .orderByAsc(CommandSubmissionCase::getSortNo));
 boolean infra = false;
 for (CommandSubmissionCase run : runs) {
  submissions.renewLease(sub.getId(), queueWorkerId, 300);
  run.setStatus("PROCESSING"); run.setUpdatedAt(LocalDateTime.now()); submissionCases.updateById(run);
  ExamCommandTestCase t = testCases.selectById(run.getTestCaseId());
  if (t == null) { run.setStatus("EXECUTION_ERROR"); run.setErrorMessage("试卷命令测试点快照不存在"); infra = true; }
  else try {
   CommandRunnerClient.EvaluationResult r = runner.evaluate(t, sub.getSourceCommand());
   boolean setup = r.errorMessage() == null && !r.timedOut() && r.setupExitCode() == 0 && !"setup".equals(r.phase());
   if (!setup) { run.setStatus("EXECUTION_ERROR"); run.setErrorMessage(clip(r.errorMessage() == null ? "初始化脚本失败" : r.errorMessage())); infra = true; }
   else if (r.timedOut() && "command".equals(r.phase())) { run.setStatus("TIME_LIMIT_EXCEEDED"); run.setErrorMessage("学生命令执行超时"); }
   else if (r.timedOut() || "validation".equals(r.phase()) || r.validationExitCode() != 0) {
    run.setStatus("EXECUTION_ERROR"); run.setErrorMessage("教师验证脚本失败或超时"); infra = true;
   } else {
    boolean pass = r.commandExitCode() == (t.getExpectedExitCode() == null ? 0 : t.getExpectedExitCode())
        && CommandOutputComparator.matches(t.getExpectedOutput(), r.validationOutput());
    run.setPassed(pass); run.setStatus(pass ? "ACCEPTED" : "WRONG_ANSWER");
    run.setActualOutput(clip(r.validationOutput()));
    run.setStderr(clip((r.commandStderr() == null ? "" : r.commandStderr()) + "\n" + (r.validationStderr() == null ? "" : r.validationStderr())));
    if (!pass) run.setErrorMessage("命令退出码或验证输出不匹配");
   }
   run.setElapsedMs(r.elapsedMs());
  } catch (RuntimeException ex) {
   run.setStatus("EXECUTION_ERROR"); run.setErrorMessage("独立运行节点暂不可用，请联系管理员"); infra = true;
  }
  run.setUpdatedAt(LocalDateTime.now()); submissionCases.updateById(run);
 }
 finish(submissions.selectById(sub.getId()), infra);
}
private void finish(CommandSubmission sub,boolean infra){if(sub==null||DONE.contains(sub.getStatus()))return;List<CommandSubmissionCase> rs=submissionCases.selectList(new LambdaQueryWrapper<CommandSubmissionCase>().eq(CommandSubmissionCase::getSubmissionId,sub.getId()).orderByAsc(CommandSubmissionCase::getSortNo));List<Integer>w=new ArrayList<>();for(CommandSubmissionCase r:rs){ExamCommandTestCase t=testCases.selectById(r.getTestCaseId());w.add(t==null?1:t.getWeight());}List<Integer> pts=ProgramEvaluationRules.allocatePoints(w,sub.getMaxScore()==null?0:sub.getMaxScore());int score=0,passed=0;for(int i=0;i<rs.size();i++){CommandSubmissionCase r=rs.get(i);int award=Boolean.TRUE.equals(r.getPassed())?pts.get(i):0;r.setAwardedScore(award);r.setUpdatedAt(LocalDateTime.now());submissionCases.updateById(r);if(Boolean.TRUE.equals(r.getPassed()))passed++;score+=award;}sub.setScore(score);sub.setPassedCases(passed);sub.setTotalCases(rs.size());sub.setStatus(infra?"FAILED":"GRADED");sub.setUpdatedAt(LocalDateTime.now());submissions.updateById(sub);applyScore(sub);}
private void applyScore(CommandSubmission sub){CommandSubmission last=latest(sub.getAttemptId(),sub.getPaperQuestionId());if(last==null||!Objects.equals(last.getId(),sub.getId()))return;ExamAnswer a=answer(sub.getAttemptId(),sub.getPaperQuestionId());if(a==null){a=new ExamAnswer();a.setAttemptId(sub.getAttemptId());a.setPaperQuestionId(sub.getPaperQuestionId());}a.setAnswerText(sub.getSourceCommand());a.setScore(sub.getScore()==null?0:sub.getScore());a.setManualPending(false);if(a.getId()==null)answers.insert(a);else answers.updateById(a);completeAttempt(sub.getAttemptId());}
private void savePending(Long aid,Long qid,String src){ExamAnswer a=answer(aid,qid);if(a==null){a=new ExamAnswer();a.setAttemptId(aid);a.setPaperQuestionId(qid);}a.setAnswerText(src);a.setScore(0);a.setCorrect(null);a.setManualPending(true);if(a.getId()==null)answers.insert(a);else answers.updateById(a);}
private void completeAttempt(Long id){ExamAttempt a=attempts.selectById(id);if(a==null||a.getSubmittedAt()==null||"IN_PROGRESS".equals(a.getStatus()))return;if(answers.selectCount(new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId,id).eq(ExamAnswer::getManualPending,true))>0)return;int total=answers.selectList(new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId,id)).stream().mapToInt(x->x.getScore()==null?0:x.getScore()).sum();a.setFinalScore(total);a.setStatus("GRADED");attempts.updateById(a);}
private CommandSubmission latest(Long aid,Long qid){return submissions.selectOne(new LambdaQueryWrapper<CommandSubmission>().eq(CommandSubmission::getAttemptId,aid).eq(CommandSubmission::getPaperQuestionId,qid).orderByDesc(CommandSubmission::getId).last("LIMIT 1"));}
private ExamAnswer answer(Long aid,Long qid){return answers.selectOne(new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId,aid).eq(ExamAnswer::getPaperQuestionId,qid).last("LIMIT 1"));}
private void ensureTime(ExamAttempt a,Exam e){LocalDateTime n=LocalDateTime.now();if(n.isAfter(a.getStartedAt().plusMinutes(e.getDurationMinutes()).plusSeconds(30))||n.isAfter(e.getEndTime().plusSeconds(30)))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"考试时间已结束");}
private CommandSubmissionView view(CommandSubmission x){return new CommandSubmissionView(x.getId(),x.getStatus(),x.getScore(),x.getMaxScore(),x.getPassedCases(),x.getTotalCases(),x.getCreatedAt(),x.getUpdatedAt());}
private String clip(String v){return v==null||v.length()<=12000?v:v.substring(0,12000);}
}