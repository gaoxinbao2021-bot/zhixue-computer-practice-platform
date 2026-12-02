package cn.zhixue.platform.controller;
import cn.zhixue.platform.dto.ApiDtos.*;
import cn.zhixue.platform.entity.*;
import cn.zhixue.platform.mapper.*;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.CourseAccessService;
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
 private final ExamPaperMapper papers;private final PaperQuestionMapper items;private final QuestionMapper questions;private final CourseMapper courses;private final CourseAccessService courseAccess;
 public PaperController(ExamPaperMapper papers,PaperQuestionMapper items,QuestionMapper questions,CourseMapper courses,CourseAccessService courseAccess){
  this.papers=papers;this.items=items;this.questions=questions;this.courses=courses;this.courseAccess=courseAccess;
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
  }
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