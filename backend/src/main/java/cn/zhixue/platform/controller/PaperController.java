package cn.zhixue.platform.controller;
import cn.zhixue.platform.dto.ApiDtos.*;
import cn.zhixue.platform.entity.*;
import cn.zhixue.platform.mapper.*;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.CourseAccessService;
import cn.zhixue.platform.service.AuditService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
@RestController @RequestMapping("/api/papers")
public class PaperController {
 private final ExamPaperMapper papers;private final PaperQuestionMapper items;private final QuestionMapper questions;private final CourseMapper courses;private final CourseAccessService courseAccess;private final ProgramTestCaseMapper programTestCases;private final ExamProgramTestCaseMapper examProgramTestCases;private final SqlTestCaseMapper sqlTestCases;private final ExamSqlTestCaseMapper examSqlTestCases;private final CommandTestCaseMapper commandTestCases;private final ExamCommandTestCaseMapper examCommandTestCases;private final AuditService audit;
 public PaperController(ExamPaperMapper papers,PaperQuestionMapper items,QuestionMapper questions,CourseMapper courses,CourseAccessService courseAccess,ProgramTestCaseMapper programTestCases,ExamProgramTestCaseMapper examProgramTestCases,SqlTestCaseMapper sqlTestCases,ExamSqlTestCaseMapper examSqlTestCases,CommandTestCaseMapper commandTestCases,ExamCommandTestCaseMapper examCommandTestCases,AuditService audit){
  this.papers=papers;this.items=items;this.questions=questions;this.courses=courses;this.courseAccess=courseAccess;this.programTestCases=programTestCases;this.examProgramTestCases=examProgramTestCases;this.sqlTestCases=sqlTestCases;this.examSqlTestCases=examSqlTestCases;this.commandTestCases=commandTestCases;this.examCommandTestCases=examCommandTestCases;this.audit=audit;
 }
 @GetMapping @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public List<ExamPaper> list(@AuthenticationPrincipal UserPrincipal user){
  LambdaQueryWrapper<ExamPaper> query=new LambdaQueryWrapper<ExamPaper>().orderByDesc(ExamPaper::getId);
  if(!"ADMIN".equals(user.getRole()))query.eq(ExamPaper::getCreatedBy,user.getId());
  return papers.selectList(query);
 }
 @PostMapping @Transactional @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public ExamPaper create(@Valid @RequestBody PaperRequest req,@AuthenticationPrincipal UserPrincipal user){
  courseAccess.requireManageAccess(req.courseId(),user);
  int total=0;
  for(PaperItemRequest pi:req.items()){
   Question q=questions.selectById(pi.questionId());
   if(q==null||!"ACTIVE".equals(q.getStatus()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"题目不存在或已停用: "+pi.questionId());
   if(!q.getCourseId().equals(req.courseId()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"试卷只能选择同一课程题目");
   if("PROGRAM".equals(q.getType()) && programTestCases.selectCount(new LambdaQueryWrapper<ProgramTestCase>()
      .eq(ProgramTestCase::getQuestionId,q.getId()))==0)
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"程序设计题必须先配置至少一个测试点再组卷: "+q.getTitle());
   if("SQL".equals(q.getType()) && sqlTestCases.selectCount(new LambdaQueryWrapper<SqlTestCase>().eq(SqlTestCase::getQuestionId,q.getId()))==0)
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"SQL 题必须先配置至少一个测试点再组卷: "+q.getTitle());
   if("COMMAND".equals(q.getType()) && commandTestCases.selectCount(new LambdaQueryWrapper<CommandTestCase>().eq(CommandTestCase::getQuestionId,q.getId()))==0)
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"命令题必须先配置至少一个命令测试点再组卷: "+q.getTitle());
   total+=pi.score();
  }
  ExamPaper p=new ExamPaper();p.setTitle(req.title());p.setCourseId(req.courseId());p.setDescription(req.description());
  p.setTotalScore(total);p.setStatus("DRAFT");p.setCreatedBy(user.getId());papers.insert(p);
  int order=1;
  for(PaperItemRequest pi:req.items()){
   Question q=questions.selectById(pi.questionId());
   PaperQuestion item=new PaperQuestion();item.setPaperId(p.getId());item.setQuestionId(q.getId());item.setSortNo(order++);
   item.setScore(pi.score());item.setSnapshotType(q.getType());item.setSnapshotTitle(q.getTitle());
   item.setSnapshotContent(q.getContent());item.setSnapshotOptionsJson(q.getOptionsJson());
   item.setSnapshotAnswerJson(q.getAnswerJson());item.setSnapshotAnalysis(q.getAnalysis());items.insert(item);
   if("PROGRAM".equals(q.getType())){
    List<ProgramTestCase> configured=programTestCases.selectList(new LambdaQueryWrapper<ProgramTestCase>()
     .eq(ProgramTestCase::getQuestionId,q.getId()).orderByAsc(ProgramTestCase::getSortNo));
    for(ProgramTestCase source:configured){
     ExamProgramTestCase snapshot=new ExamProgramTestCase();snapshot.setPaperQuestionId(item.getId());
     snapshot.setSortNo(source.getSortNo());snapshot.setInputText(source.getInputText());
     snapshot.setExpectedOutput(source.getExpectedOutput());snapshot.setWeight(source.getWeight());
     snapshot.setHidden(source.getHidden());examProgramTestCases.insert(snapshot);
    }
   }
   if("SQL".equals(q.getType())){List<SqlTestCase> configured=sqlTestCases.selectList(new LambdaQueryWrapper<SqlTestCase>().eq(SqlTestCase::getQuestionId,q.getId()).orderByAsc(SqlTestCase::getSortNo));for(SqlTestCase source:configured){ExamSqlTestCase snapshot=new ExamSqlTestCase();snapshot.setPaperQuestionId(item.getId());snapshot.setSortNo(source.getSortNo());snapshot.setSetupSql(source.getSetupSql());snapshot.setValidationSql(source.getValidationSql());snapshot.setExpectedResultJson(source.getExpectedResultJson());snapshot.setWeight(source.getWeight());snapshot.setHidden(source.getHidden());examSqlTestCases.insert(snapshot);}}
   if("COMMAND".equals(q.getType())){List<CommandTestCase> configured=commandTestCases.selectList(new LambdaQueryWrapper<CommandTestCase>().eq(CommandTestCase::getQuestionId,q.getId()).orderByAsc(CommandTestCase::getSortNo));for(CommandTestCase source:configured){ExamCommandTestCase snapshot=new ExamCommandTestCase();snapshot.setPaperQuestionId(item.getId());snapshot.setSortNo(source.getSortNo());snapshot.setShell(source.getShell());snapshot.setSetupScript(source.getSetupScript());snapshot.setValidationScript(source.getValidationScript());snapshot.setExpectedOutput(source.getExpectedOutput());snapshot.setExpectedExitCode(source.getExpectedExitCode());snapshot.setWeight(source.getWeight());snapshot.setHidden(source.getHidden());snapshot.setTimeoutSeconds(source.getTimeoutSeconds());examCommandTestCases.insert(snapshot);}}
  }
  audit.record(user,"PAPER_CREATED","PAPER","PAPER",p.getId(),"创建试卷，courseId="+p.getCourseId()+"，题目数="+req.items().size()+"，总分="+p.getTotalScore());
  return p;
 }
 @GetMapping("/{id}") @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public Object detail(@PathVariable Long id,@AuthenticationPrincipal UserPrincipal user){
  ExamPaper p=papers.selectById(id);if(p==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  if(!"ADMIN".equals(user.getRole())&&!java.util.Objects.equals(p.getCreatedBy(),user.getId()))
   throw new ResponseStatusException(HttpStatus.FORBIDDEN,"只能查看自己创建的试卷");
  List<PaperQuestion> list=items.selectList(new LambdaQueryWrapper<PaperQuestion>().eq(PaperQuestion::getPaperId,id).orderByAsc(PaperQuestion::getSortNo));
  return java.util.Map.of("paper",p,"items",list);
 }
}