package cn.zhixue.platform.controller;
import cn.zhixue.platform.dto.ApiDtos.*;
import cn.zhixue.platform.entity.*;
import cn.zhixue.platform.mapper.*;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.PaperAccessService;
import cn.zhixue.platform.service.AuditService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/exams")
public class ExamController {
 private final ExamMapper exams;
 private final ExamPaperMapper papers;
 private final ExamAttemptMapper attempts;
 private final PaperQuestionMapper items;
 private final ExamClassMapper examClasses;
 private final SchoolClassMapper classes;
 private final PaperAccessService paperAccess;
 private final AuditService audit;
 public ExamController(ExamMapper exams,ExamPaperMapper papers,ExamAttemptMapper attempts,
   PaperQuestionMapper items,ExamClassMapper examClasses,SchoolClassMapper classes,PaperAccessService paperAccess,AuditService audit){
  this.exams=exams;this.papers=papers;this.attempts=attempts;this.items=items;this.examClasses=examClasses;this.classes=classes;this.paperAccess=paperAccess;this.audit=audit;
 }
 @PostMapping
 @Transactional
 @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public Exam create(@Valid @RequestBody ExamRequest req,@AuthenticationPrincipal UserPrincipal user){
  ExamPaper paper=papers.selectById(req.paperId());
  if(paper==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"试卷不存在");
  paperAccess.requireManageAccess(req.paperId(),user);
  if(!req.endTime().isAfter(req.startTime()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"结束时间必须晚于开始时间");
  if(req.startTime().isBefore(LocalDateTime.now().minusMinutes(1)))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"考试开始时间不能设置为过去");
  if(req.classIds()!=null)for(Long classId:req.classIds())if(classes.selectById(classId)==null)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"指定的班级不存在: "+classId);
  Exam e=new Exam();e.setPaperId(req.paperId());e.setTitle(req.title());e.setStartTime(req.startTime());e.setEndTime(req.endTime());
  e.setDurationMinutes(req.durationMinutes());e.setMaxAttempts(req.maxAttempts()==null?1:req.maxAttempts());
  e.setPublishScores(false);e.setShuffleQuestions(false);
  e.setStatus("PUBLISHED");e.setCreatedBy(user.getId());exams.insert(e);
  if(req.classIds()!=null)for(Long classId:req.classIds().stream().distinct().toList()){
   ExamClass scope=new ExamClass();scope.setExamId(e.getId());scope.setClassId(classId);examClasses.insert(scope);
  }
  paper.setStatus("PUBLISHED");papers.updateById(paper);
  audit.record(user,"EXAM_PUBLISHED","EXAM","EXAM",e.getId(),"发布考试，paperId="+e.getPaperId()+"，classCount="+(req.classIds()==null?0:req.classIds().size()));
  return e;
 }
 @GetMapping
 @PreAuthorize("hasRole('STUDENT')")
 public List<ExamView> available(@AuthenticationPrincipal UserPrincipal user){
  LocalDateTime now=LocalDateTime.now();
  List<Long> attemptedIds=attempts.selectList(new LambdaQueryWrapper<ExamAttempt>().eq(ExamAttempt::getUserId,user.getId()))
   .stream().map(ExamAttempt::getExamId).distinct().toList();
  List<Exam> candidates=exams.selectList(new LambdaQueryWrapper<Exam>().eq(Exam::getStatus,"PUBLISHED")
   .and(w->w.ge(Exam::getEndTime,now).or(attemptedIds.size()>0,x->x.in(Exam::getId,attemptedIds)))
   .orderByAsc(Exam::getStartTime));
  return candidates.stream().filter(e->isVisibleTo(e.getId(),user.getClassId()))
   .map(e->new ExamView(e.getId(),e.getTitle(),e.getStartTime(),e.getEndTime(),e.getDurationMinutes(),e.getStatus())).toList();
 }
 @GetMapping("/manage")
 @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public List<Exam> manage(@AuthenticationPrincipal UserPrincipal user){
  LambdaQueryWrapper<Exam> query=new LambdaQueryWrapper<Exam>().orderByDesc(Exam::getId);
  if(!"ADMIN".equals(user.getRole()))query.eq(Exam::getCreatedBy,user.getId());
  return exams.selectList(query);
 }
 @GetMapping("/{id}/questions")
 @PreAuthorize("hasRole('STUDENT')")
 public List<PaperQuestionView> questions(@PathVariable Long id,@AuthenticationPrincipal UserPrincipal user){
  Exam e=exams.selectById(id);
  if(e==null||!"PUBLISHED".equals(e.getStatus()))throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  if(!isVisibleTo(id,user.getClassId()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"本场考试不属于你的班级");
  Long count=attempts.selectCount(new LambdaQueryWrapper<ExamAttempt>().eq(ExamAttempt::getExamId,id)
   .eq(ExamAttempt::getUserId,user.getId()).eq(ExamAttempt::getStatus,"IN_PROGRESS"));
  if(count==0)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"请先开始考试");
  return items.selectList(new LambdaQueryWrapper<PaperQuestion>().eq(PaperQuestion::getPaperId,e.getPaperId()).orderByAsc(PaperQuestion::getSortNo))
   .stream().map(i->new PaperQuestionView(i.getId(),i.getQuestionId(),i.getSortNo(),i.getScore(),i.getSnapshotType(),i.getSnapshotTitle(),i.getSnapshotContent(),i.getSnapshotOptionsJson())).toList();
 }
 private boolean isVisibleTo(Long examId,Long classId){
  List<ExamClass> scopes=examClasses.selectList(new LambdaQueryWrapper<ExamClass>().eq(ExamClass::getExamId,examId));
  return scopes.isEmpty() || (classId!=null && scopes.stream().anyMatch(s->s.getClassId().equals(classId)));
 }
}