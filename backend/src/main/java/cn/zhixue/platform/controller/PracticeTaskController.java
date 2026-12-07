package cn.zhixue.platform.controller;

import cn.zhixue.platform.entity.*;
import cn.zhixue.platform.mapper.*;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/practice-tasks")
public class PracticeTaskController {
    public record TaskRequest(
            @NotNull Long courseId,
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 12000) String description,
            @Size(max = 6000) String objectives,
            @Size(max = 6000) String rubricText,
            @NotNull @Min(1) @Max(1000) Integer totalScore,
            @NotNull @Min(0) Integer processMaxScore,
            LocalDateTime dueAt,
            @Size(max = 100) List<Long> classIds) {}
    public record ProgressRequest(
            @NotBlank @Pattern(regexp = "PLAN|PRACTICE|DEBUG|REFLECTION|OTHER") String stage,
            @NotBlank @Size(max = 2000) String content,
            @Size(max = 500) String evidenceReference) {}
    public record SubmitRequest(
            @NotBlank @Size(max = 50000) String workContent,
            @Size(max = 5000) String reflection) {}
    public record GradeRequest(
            @NotNull @Min(0) Integer processScore,
            @NotNull @Min(0) Integer resultScore,
            @Size(max = 3000) String teacherComment) {}
    public record ReturnRequest(@NotBlank @Size(max = 3000) String teacherComment) {}

    public record TaskSummary(
            Long id, Long courseId, String courseName, String title, String description,
            String objectives, String rubricText, Integer totalScore, Integer processMaxScore,
            LocalDateTime dueAt, String status, List<Long> classIds,
            String submissionStatus, Integer score, String teacherComment) {}
    public record ProgressView(Long id, String stage, String content, String evidenceReference, LocalDateTime createdAt) {}
    public record SubmissionSummary(
            Long id, Long taskId, Long studentId, String studentName, String status,
            String workContent, String reflection, Integer processScore, Integer resultScore,
            Integer score, String teacherComment, LocalDateTime submittedAt, LocalDateTime gradedAt) {}
    public record MyWorkView(TaskSummary task, SubmissionSummary submission, List<ProgressView> progress) {}
    public record ReviewView(TaskSummary task, SubmissionSummary submission, List<ProgressView> progress) {}

    private final PracticeTaskMapper tasks;
    private final PracticeTaskClassMapper taskClasses;
    private final PracticeTaskSubmissionMapper submissions;
    private final PracticeTaskProgressMapper progress;
    private final CourseMapper courses;
    private final UserMapper users;
    private final CourseAccessService courseAccess;
    private final SchoolClassAccessService classAccess;
    private final PracticeTaskScoreRules scoreRules;
    private final AuditService audit;

    public PracticeTaskController(PracticeTaskMapper tasks, PracticeTaskClassMapper taskClasses,
            PracticeTaskSubmissionMapper submissions, PracticeTaskProgressMapper progress,
            CourseMapper courses, UserMapper users, CourseAccessService courseAccess,
            SchoolClassAccessService classAccess, PracticeTaskScoreRules scoreRules, AuditService audit) {
        this.tasks = tasks;
        this.taskClasses = taskClasses;
        this.submissions = submissions;
        this.progress = progress;
        this.courses = courses;
        this.users = users;
        this.courseAccess = courseAccess;
        this.classAccess = classAccess;
        this.scoreRules = scoreRules;
        this.audit = audit;
    }

    @GetMapping("/manage")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public List<TaskSummary> manage(@AuthenticationPrincipal UserPrincipal actor) {
        LambdaQueryWrapper<PracticeTask> query = new LambdaQueryWrapper<PracticeTask>().orderByDesc(PracticeTask::getId);
        if (!"ADMIN".equals(actor.getRole())) query.eq(PracticeTask::getCreatedBy, actor.getId());
        return tasks.selectList(query).stream().map(task -> summary(task, null)).toList();
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    @Transactional
    public TaskSummary create(@Valid @RequestBody TaskRequest request, @AuthenticationPrincipal UserPrincipal actor) {
        courseAccess.requireManageAccess(request.courseId(), actor);
        validateScoreConfiguration(request.totalScore(), request.processMaxScore());
        List<Long> allowedClasses = classAccess.visibleClassIds(actor);
        List<Long> classIds = normalizedClassIds(request.classIds());
        if (classIds.isEmpty() && "TEACHER".equals(actor.getRole())) {
            if (allowedClasses.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先创建或关联至少一个本人管理的班级");
            classIds = allowedClasses;
        }
        if (!allowedClasses.containsAll(classIds)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只能给自己管理范围内的班级布置任务");
        }
        PracticeTask task = new PracticeTask();
        apply(task, request);
        task.setStatus("DRAFT");
        task.setCreatedBy(actor.getId());
        tasks.insert(task);
        replaceClasses(task.getId(), classIds);
        audit.record(actor, "PRACTICE_TASK_CREATED", "PRACTICE", "TASK", task.getId(), "创建实训任务");
        return summary(task, null);
    }

    @PutMapping("/{taskId}")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    @Transactional
    public TaskSummary update(@PathVariable Long taskId, @Valid @RequestBody TaskRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        PracticeTask task = requireManageTask(taskId, actor);
        if (!"DRAFT".equals(task.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "只有草稿任务可以修改");
        }
        courseAccess.requireManageAccess(request.courseId(), actor);
        validateScoreConfiguration(request.totalScore(), request.processMaxScore());
        List<Long> allowedClasses = classAccess.visibleClassIds(actor);
        List<Long> classIds = normalizedClassIds(request.classIds());
        if (classIds.isEmpty() && "TEACHER".equals(actor.getRole())) {
            if (allowedClasses.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先创建或关联至少一个本人管理的班级");
            classIds = allowedClasses;
        }
        if (!allowedClasses.containsAll(classIds)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只能给自己管理范围内的班级布置任务");
        }
        apply(task, request);
        tasks.updateById(task);
        replaceClasses(taskId, classIds);
        audit.record(actor, "PRACTICE_TASK_UPDATED", "PRACTICE", "TASK", taskId, "修改实训任务草稿");
        return summary(task, null);
    }

    @PostMapping("/{taskId}/publish")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public TaskSummary publish(@PathVariable Long taskId, @AuthenticationPrincipal UserPrincipal actor) {
        PracticeTask task = requireManageTask(taskId, actor);
        if (!"DRAFT".equals(task.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "只有草稿任务可以发布");
        }
        if (task.getDueAt() != null && !task.getDueAt().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "截止时间必须晚于当前时间");
        }
        task.setStatus("PUBLISHED");
        tasks.updateById(task);
        audit.record(actor, "PRACTICE_TASK_PUBLISHED", "PRACTICE", "TASK", taskId, "发布实训任务");
        return summary(task, null);
    }

    @PostMapping("/{taskId}/close")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public TaskSummary close(@PathVariable Long taskId, @AuthenticationPrincipal UserPrincipal actor) {
        PracticeTask task = requireManageTask(taskId, actor);
        if (!"PUBLISHED".equals(task.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "只有已发布任务可以关闭");
        }
        task.setStatus("CLOSED");
        tasks.updateById(task);
        audit.record(actor, "PRACTICE_TASK_CLOSED", "PRACTICE", "TASK", taskId, "关闭实训任务");
        return summary(task, null);
    }

    @GetMapping("/assigned")
    @PreAuthorize("hasRole('STUDENT')")
    public List<TaskSummary> assigned(@AuthenticationPrincipal UserPrincipal student) {
        return tasks.selectList(new LambdaQueryWrapper<PracticeTask>()
                .in(PracticeTask::getStatus, List.of("PUBLISHED", "CLOSED")).orderByAsc(PracticeTask::getDueAt))
                .stream().filter(task -> isAssignedToStudent(task.getId(), student))
                .map(task -> summary(task, ownSubmission(task.getId(), student.getId()))).toList();
    }

    @GetMapping("/{taskId}/my-work")
    @PreAuthorize("hasRole('STUDENT')")
    public MyWorkView myWork(@PathVariable Long taskId, @AuthenticationPrincipal UserPrincipal student) {
        PracticeTask task = requireStudentTask(taskId, student);
        PracticeTaskSubmission submission = ownSubmission(taskId, student.getId());
        return new MyWorkView(summary(task, submission), submissionView(submission, student.getDisplayName()),
                progressViews(taskId, student.getId()));
    }

    @PostMapping("/{taskId}/progress")
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional
    public ProgressView addProgress(@PathVariable Long taskId, @Valid @RequestBody ProgressRequest request,
            @AuthenticationPrincipal UserPrincipal student) {
        PracticeTask task = requireStudentTask(taskId, student);
        ensureBeforeDeadline(task);
        PracticeTaskSubmission submission = getOrCreateDraft(taskId, student.getId());
        if (!List.of("DRAFT", "RETURNED").contains(submission.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "提交或已评分的任务不能继续追加过程记录");
        }
        PracticeTaskProgress row = new PracticeTaskProgress();
        row.setTaskId(taskId);
        row.setStudentId(student.getId());
        row.setStage(request.stage());
        row.setContent(request.content().trim());
        row.setEvidenceReference(blankToNull(request.evidenceReference()));
        progress.insert(row);
        return new ProgressView(row.getId(), row.getStage(), row.getContent(), row.getEvidenceReference(), row.getCreatedAt());
    }

    @PostMapping("/{taskId}/submit")
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional
    public SubmissionSummary submit(@PathVariable Long taskId, @Valid @RequestBody SubmitRequest request,
            @AuthenticationPrincipal UserPrincipal student) {
        PracticeTask task = requireStudentTask(taskId, student);
        ensureBeforeDeadline(task);
        PracticeTaskSubmission submission = getOrCreateDraft(taskId, student.getId());
        if (!List.of("DRAFT", "RETURNED").contains(submission.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "当前任务状态不允许重复提交");
        }
        if (progress.selectCount(new LambdaQueryWrapper<PracticeTaskProgress>()
                .eq(PracticeTaskProgress::getTaskId, taskId)
                .eq(PracticeTaskProgress::getStudentId, student.getId())) < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先记录至少一条计划、实操、调试或反思过程");
        }
        submission.setWorkContent(request.workContent().trim());
        submission.setReflection(blankToNull(request.reflection()));
        submission.setStatus("SUBMITTED");
        submission.setSubmittedAt(LocalDateTime.now());
        submissions.updateById(submission);
        audit.record(student, "PRACTICE_TASK_SUBMITTED", "PRACTICE", "SUBMISSION", submission.getId(), "学生提交实训成果，taskId=" + taskId);
        return submissionView(submission, student.getDisplayName());
    }

    @GetMapping("/{taskId}/submissions")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public List<SubmissionSummary> taskSubmissions(@PathVariable Long taskId,
            @AuthenticationPrincipal UserPrincipal actor) {
        requireManageTask(taskId, actor);
        List<PracticeTaskSubmission> rows = submissions.selectList(new LambdaQueryWrapper<PracticeTaskSubmission>()
                .eq(PracticeTaskSubmission::getTaskId, taskId).orderByDesc(PracticeTaskSubmission::getSubmittedAt));
        if (rows.isEmpty()) return List.of();
        List<Long> studentIds = rows.stream().map(PracticeTaskSubmission::getStudentId).distinct().toList();
        Map<Long, String> names = new HashMap<>();
        users.selectList(new LambdaQueryWrapper<User>().in(User::getId, studentIds))
                .forEach(user -> names.put(user.getId(), user.getDisplayName()));
        return rows.stream().map(row -> submissionView(row, names.getOrDefault(row.getStudentId(), "学生已删除"))).toList();
    }

    @GetMapping("/submissions/{submissionId}/review")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public ReviewView review(@PathVariable Long submissionId, @AuthenticationPrincipal UserPrincipal actor) {
        PracticeTaskSubmission submission = requireSubmission(submissionId);
        PracticeTask task = requireManageTask(submission.getTaskId(), actor);
        User student = users.selectById(submission.getStudentId());
        return new ReviewView(summary(task, submission),
                submissionView(submission, student == null ? "学生已删除" : student.getDisplayName()),
                progressViews(task.getId(), submission.getStudentId()));
    }

    @PostMapping("/submissions/{submissionId}/grade")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    @Transactional
    public SubmissionSummary grade(@PathVariable Long submissionId, @Valid @RequestBody GradeRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        PracticeTaskSubmission submission = requireSubmission(submissionId);
        PracticeTask task = requireManageTask(submission.getTaskId(), actor);
        if (!"SUBMITTED".equals(submission.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "只有待评价的已提交成果可以评分");
        }
        int score = scoreRules.totalScore(task, request.processScore(), request.resultScore());
        submission.setProcessScore(request.processScore());
        submission.setResultScore(request.resultScore());
        submission.setScore(score);
        submission.setTeacherComment(blankToNull(request.teacherComment()));
        submission.setGradedBy(actor.getId());
        submission.setGradedAt(LocalDateTime.now());
        submission.setStatus("GRADED");
        submissions.updateById(submission);
        audit.record(actor, "PRACTICE_TASK_GRADED", "PRACTICE", "SUBMISSION", submissionId,
                "教师完成过程与成果评价，score=" + score);
        User student = users.selectById(submission.getStudentId());
        return submissionView(submission, student == null ? "学生已删除" : student.getDisplayName());
    }

    @PostMapping("/submissions/{submissionId}/return")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    @Transactional
    public SubmissionSummary returnForRevision(@PathVariable Long submissionId, @Valid @RequestBody ReturnRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        PracticeTaskSubmission submission = requireSubmission(submissionId);
        requireManageTask(submission.getTaskId(), actor);
        if (!"SUBMITTED".equals(submission.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "只有待评价成果可以退回修改");
        }
        submission.setStatus("RETURNED");
        submission.setTeacherComment(request.teacherComment().trim());
        submission.setGradedBy(actor.getId());
        submission.setGradedAt(null);
        submissions.updateById(submission);
        audit.record(actor, "PRACTICE_TASK_RETURNED", "PRACTICE", "SUBMISSION", submissionId, "教师退回实训成果要求修改");
        User student = users.selectById(submission.getStudentId());
        return submissionView(submission, student == null ? "学生已删除" : student.getDisplayName());
    }

    private void apply(PracticeTask task, TaskRequest request) {
        task.setCourseId(request.courseId());
        task.setTitle(request.title().trim());
        task.setDescription(request.description().trim());
        task.setObjectives(blankToNull(request.objectives()));
        task.setRubricText(blankToNull(request.rubricText()));
        task.setTotalScore(request.totalScore());
        task.setProcessMaxScore(request.processMaxScore());
        task.setDueAt(request.dueAt());
    }

    private void validateScoreConfiguration(Integer total, Integer processMax) {
        if (processMax == null || processMax > total) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "过程分上限不能超过任务总分");
        }
    }

    private List<Long> normalizedClassIds(List<Long> ids) {
        if (ids == null) return List.of();
        return ids.stream().filter(Objects::nonNull).distinct().toList();
    }

    private void replaceClasses(Long taskId, List<Long> classIds) {
        taskClasses.delete(new LambdaQueryWrapper<PracticeTaskClass>().eq(PracticeTaskClass::getTaskId, taskId));
        for (Long classId : classIds) {
            PracticeTaskClass relation = new PracticeTaskClass();
            relation.setTaskId(taskId);
            relation.setClassId(classId);
            taskClasses.insert(relation);
        }
    }

    private PracticeTask requireManageTask(Long taskId, UserPrincipal actor) {
        PracticeTask task = tasks.selectById(taskId);
        if (task == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "实训任务不存在");
        if (actor == null || (!"ADMIN".equals(actor.getRole()) && !Objects.equals(task.getCreatedBy(), actor.getId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只能管理自己创建的实训任务");
        }
        return task;
    }

    private PracticeTask requireStudentTask(Long taskId, UserPrincipal student) {
        PracticeTask task = tasks.selectById(taskId);
        if (task == null || !List.of("PUBLISHED", "CLOSED").contains(task.getStatus())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "实训任务不存在或尚未开放");
        }
        if (!isAssignedToStudent(taskId, student)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "该任务未分配给你的班级");
        }
        return task;
    }

    private boolean isAssignedToStudent(Long taskId, UserPrincipal student) {
        List<PracticeTaskClass> scopes = taskClasses.selectList(new LambdaQueryWrapper<PracticeTaskClass>()
                .eq(PracticeTaskClass::getTaskId, taskId));
        return scopes.isEmpty() || (student.getClassId() != null
                && scopes.stream().anyMatch(scope -> Objects.equals(scope.getClassId(), student.getClassId())));
    }

    private void ensureBeforeDeadline(PracticeTask task) {
        if (!"PUBLISHED".equals(task.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "任务已关闭，不能再新增过程记录或提交成果");
        }
        if (task.getDueAt() != null && LocalDateTime.now().isAfter(task.getDueAt())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "任务已超过截止时间，不能再提交或追加过程记录");
        }
    }

    private PracticeTaskSubmission ownSubmission(Long taskId, Long studentId) {
        return submissions.selectOne(new LambdaQueryWrapper<PracticeTaskSubmission>()
                .eq(PracticeTaskSubmission::getTaskId, taskId)
                .eq(PracticeTaskSubmission::getStudentId, studentId).last("LIMIT 1"));
    }

    private PracticeTaskSubmission getOrCreateDraft(Long taskId, Long studentId) {
        PracticeTaskSubmission current = ownSubmission(taskId, studentId);
        if (current != null) return current;
        current = new PracticeTaskSubmission();
        current.setTaskId(taskId);
        current.setStudentId(studentId);
        current.setStatus("DRAFT");
        current.setProcessScore(0);
        current.setResultScore(0);
        current.setScore(0);
        submissions.insert(current);
        return current;
    }

    private PracticeTaskSubmission requireSubmission(Long id) {
        PracticeTaskSubmission submission = submissions.selectById(id);
        if (submission == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "实训提交记录不存在");
        return submission;
    }

    private List<ProgressView> progressViews(Long taskId, Long studentId) {
        return progress.selectList(new LambdaQueryWrapper<PracticeTaskProgress>()
                .eq(PracticeTaskProgress::getTaskId, taskId)
                .eq(PracticeTaskProgress::getStudentId, studentId)
                .orderByAsc(PracticeTaskProgress::getCreatedAt)
                .orderByAsc(PracticeTaskProgress::getId))
                .stream().map(row -> new ProgressView(row.getId(), row.getStage(), row.getContent(),
                        row.getEvidenceReference(), row.getCreatedAt())).toList();
    }

    private TaskSummary summary(PracticeTask task, PracticeTaskSubmission submission) {
        Course course = courses.selectById(task.getCourseId());
        List<Long> classIds = taskClasses.selectList(new LambdaQueryWrapper<PracticeTaskClass>()
                .eq(PracticeTaskClass::getTaskId, task.getId()))
                .stream().map(PracticeTaskClass::getClassId).toList();
        return new TaskSummary(task.getId(), task.getCourseId(), course == null ? "" : course.getName(),
                task.getTitle(), task.getDescription(), task.getObjectives(), task.getRubricText(),
                task.getTotalScore(), task.getProcessMaxScore(), task.getDueAt(), task.getStatus(), classIds,
                submission == null ? null : submission.getStatus(),
                submission == null ? null : submission.getScore(),
                submission == null ? null : submission.getTeacherComment());
    }

    private SubmissionSummary submissionView(PracticeTaskSubmission submission, String studentName) {
        if (submission == null) return null;
        return new SubmissionSummary(submission.getId(), submission.getTaskId(), submission.getStudentId(),
                studentName, submission.getStatus(), submission.getWorkContent(), submission.getReflection(),
                submission.getProcessScore(), submission.getResultScore(), submission.getScore(),
                submission.getTeacherComment(), submission.getSubmittedAt(), submission.getGradedAt());
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}