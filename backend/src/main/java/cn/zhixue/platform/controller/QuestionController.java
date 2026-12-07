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
import java.util.*;

@RestController
@RequestMapping("/api/questions")
public class QuestionController {
 private final QuestionMapper questions;
 private final QuestionTagMapper relations;
 private final TagMapper tags;
 private final CourseAccessService courseAccess;
 private final AuditService audit;
 public QuestionController(QuestionMapper questions,QuestionTagMapper relations,TagMapper tags,CourseAccessService courseAccess,AuditService audit){
  this.questions=questions;this.relations=relations;this.tags=tags;this.courseAccess=courseAccess;this.audit=audit;
 }

 @GetMapping
 public List<QuestionView> list(@RequestParam(required=false) Long courseId,
   @RequestParam(required=false) String type,@RequestParam(required=false) String keyword,
   @RequestParam(required=false) String tagIds,@RequestParam(defaultValue="any") String tagMode,
   @AuthenticationPrincipal UserPrincipal actor){
  List<Long> visibleCourseIds=courseAccess.visibleCourseIds(actor);
  if(courseId!=null&&!visibleCourseIds.contains(courseId))
   throw new ResponseStatusException(HttpStatus.FORBIDDEN,"无权检索该课程题目");
  if(visibleCourseIds.isEmpty())return List.of();
  var query=new LambdaQueryWrapper<Question>().eq(Question::getStatus,"ACTIVE")
   .in(Question::getCourseId,visibleCourseIds)
   .eq(courseId!=null,Question::getCourseId,courseId)
   .eq(type!=null&&!type.isBlank(),Question::getType,type==null?null:type.toUpperCase(Locale.ROOT))
   .like(keyword!=null&&!keyword.isBlank(),Question::getTitle,keyword)
   .orderByDesc(Question::getId);
  List<Question> found=questions.selectList(query);
  if(tagIds!=null&&!tagIds.isBlank()){
   Set<Long> wanted=new LinkedHashSet<>();
   for(String id:tagIds.split(",")) try{wanted.add(Long.parseLong(id.trim()));}catch(NumberFormatException ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"tagIds格式错误");}
   Map<Long,Set<Long>> matched=new HashMap<>();
   for(QuestionTag rel:relations.selectList(new LambdaQueryWrapper<QuestionTag>().in(QuestionTag::getTagId,wanted))){
    matched.computeIfAbsent(rel.getQuestionId(),k->new HashSet<>()).add(rel.getTagId());
   }
   boolean all="all".equalsIgnoreCase(tagMode);
   found.removeIf(q->{Set<Long> hit=matched.getOrDefault(q.getId(),Set.of());return all?!hit.containsAll(wanted):Collections.disjoint(hit,wanted);});
  }
  return found.stream().map(this::view).toList();
 }

 @PostMapping
 @Transactional
 @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public QuestionView create(@Valid @RequestBody QuestionRequest req,@AuthenticationPrincipal UserPrincipal user){
  courseAccess.requireManageAccess(req.courseId(),user);
  Question q=from(req);q.setCreatedBy(user.getId());q.setStatus("ACTIVE");questions.insert(q);
  replaceTags(q.getId(),req.tagIds());
  audit.record(user,"QUESTION_CREATED","QUESTION","QUESTION",q.getId(),"创建题目，type="+q.getType()+"，courseId="+q.getCourseId());
  return view(q);
 }

 @PutMapping("/{id}")
 @Transactional
 @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public QuestionView update(@PathVariable Long id,@Valid @RequestBody QuestionRequest req,@AuthenticationPrincipal UserPrincipal user){
  Question old=questions.selectById(id);if(old==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"题目不存在");
  ensureOwner(old,user);
  courseAccess.requireManageAccess(req.courseId(),user);
  Question q=from(req);q.setId(id);q.setCreatedBy(old.getCreatedBy());q.setStatus(old.getStatus());questions.updateById(q);
  replaceTags(id,req.tagIds());
  audit.record(user,"QUESTION_UPDATED","QUESTION","QUESTION",id,"修改题目，type="+q.getType()+"，courseId="+q.getCourseId());
  return view(q);
 }

 @DeleteMapping("/{id}")
 @Transactional
 @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
 public void disable(@PathVariable Long id,@AuthenticationPrincipal UserPrincipal user){
  Question q=questions.selectById(id);if(q==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  ensureOwner(q,user);
  q.setStatus("DISABLED");questions.updateById(q);
  audit.record(user,"QUESTION_DISABLED","QUESTION","QUESTION",id,"停用题目，type="+q.getType());
 }

 private void ensureOwner(Question question,UserPrincipal user){
  if(user==null||(!"ADMIN".equals(user.getRole())&&!Objects.equals(question.getCreatedBy(),user.getId())))
   throw new ResponseStatusException(HttpStatus.FORBIDDEN,"只能修改或停用自己创建的题目");
 }

 private Question from(QuestionRequest r){
  Set<String> types=Set.of("SINGLE_CHOICE","MULTIPLE_CHOICE","TRUE_FALSE","FILL_BLANK","COMMAND","SQL","PROGRAM","SHORT_ANSWER");
  String type=r.type().toUpperCase(Locale.ROOT);
  if(!types.contains(type))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"不支持的题型");
  Question q=new Question();q.setCourseId(r.courseId());q.setType(type);q.setTitle(r.title());q.setContent(r.content());
  q.setOptionsJson(r.optionsJson());q.setAnswerJson(r.answerJson());q.setAnalysis(r.analysis());
  q.setDifficulty(r.difficulty()==null?"MEDIUM":r.difficulty());q.setDefaultScore(r.defaultScore()==null?5:r.defaultScore());
  return q;
 }
 private void replaceTags(Long questionId,List<Long> tagIds){
  relations.delete(new LambdaQueryWrapper<QuestionTag>().eq(QuestionTag::getQuestionId,questionId));
  if(tagIds==null)return;
  for(Long tagId:new LinkedHashSet<>(tagIds)){
   if(tags.selectById(tagId)==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"标签不存在: "+tagId);
   QuestionTag rel=new QuestionTag();rel.setQuestionId(questionId);rel.setTagId(tagId);relations.insert(rel);
  }
 }
 private QuestionView view(Question q){
  List<Long> ids=relations.selectList(new LambdaQueryWrapper<QuestionTag>().eq(QuestionTag::getQuestionId,q.getId()))
   .stream().map(QuestionTag::getTagId).toList();
  return new QuestionView(q.getId(),q.getCourseId(),q.getType(),q.getTitle(),q.getContent(),q.getOptionsJson(),q.getDifficulty(),q.getDefaultScore(),ids);
 }
}