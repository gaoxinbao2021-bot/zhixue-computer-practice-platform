package cn.zhixue.platform.service;

import cn.zhixue.platform.config.SqlEvaluationProperties;
import cn.zhixue.platform.dto.SqlDtos.SqlSubmissionRequest;
import cn.zhixue.platform.dto.SqlDtos.SqlSubmissionView;
import cn.zhixue.platform.entity.*;
import cn.zhixue.platform.mapper.*;
import cn.zhixue.platform.security.UserPrincipal;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

/** Isolated SQL test-case runner and weighted score write-back service. */
@Service
public class SqlEvaluationService {
    private static final Set<String> TERMINAL = Set.of("GRADED", "FAILED");
    private final SqlSubmissionMapper submissions;
    private final SqlSubmissionCaseMapper submissionCases;
    private final ExamSqlTestCaseMapper testCases;
    private final PaperQuestionMapper paperQuestions;
    private final ExamAttemptMapper attempts;
    private final ExamMapper exams;
    private final ExamAnswerMapper answers;
    private final SqlSandboxService sandbox;
    private final SqlEvaluationProperties limits;
    private final ExamAccessService examAccess;

    public SqlEvaluationService(SqlSubmissionMapper submissions, SqlSubmissionCaseMapper submissionCases,
            ExamSqlTestCaseMapper testCases, PaperQuestionMapper paperQuestions,
            ExamAttemptMapper attempts, ExamMapper exams, ExamAnswerMapper answers,
            SqlSandboxService sandbox, SqlEvaluationProperties limits, ExamAccessService examAccess) {
        this.submissions = submissions;
        this.submissionCases = submissionCases;
        this.testCases = testCases;
        this.paperQuestions = paperQuestions;
        this.attempts = attempts;
        this.exams = exams;
        this.answers = answers;
        this.sandbox = sandbox;
        this.limits = limits;
        this.examAccess = examAccess;
    }

    public SqlSubmissionView submit(Long attemptId, SqlSubmissionRequest request, UserPrincipal user) {
        ExamAttempt attempt = attempts.selectById(attemptId);
        if (attempt == null || !Objects.equals(attempt.getUserId(), user.getId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "答卷不存在");
        if (!"IN_PROGRESS".equals(attempt.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "答卷已提交，不能再提交 SQL");
        Exam exam = exams.selectById(attempt.getExamId());
        if (exam == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "考试不存在");
        ensureWithinTime(attempt, exam);

        PaperQuestion question = paperQuestions.selectById(request.paperQuestionId());
        if (question == null || !"SQL".equals(question.getSnapshotType())
                || !Objects.equals(question.getPaperId(), exam.getPaperId()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该题目不是本场考试中的 SQL 题");
        if (request.sourceSql().length() > limits.getMaxSourceChars())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SQL 脚本超过允许长度");
        if (!sandbox.available())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "独立 MySQL Lab 服务未配置，暂时不能提交 SQL 自动评测");

        List<ExamSqlTestCase> cases = testCases.selectList(new LambdaQueryWrapper<ExamSqlTestCase>()
                .eq(ExamSqlTestCase::getPaperQuestionId, question.getId())
                .orderByAsc(ExamSqlTestCase::getSortNo));
        if (cases.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT, "该 SQL 题没有配置测试点");
        if (cases.size() > limits.getMaxCases())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该 SQL 题测试点数量超过当前限制");

        SqlSubmission submission = new SqlSubmission();
        submission.setAttemptId(attemptId);
        submission.setPaperQuestionId(question.getId());
        submission.setUserId(user.getId());
        submission.setSourceSql(request.sourceSql());
        submission.setStatus("QUEUED");
        submission.setScore(0);
        submission.setMaxScore(question.getScore());
        submission.setPassedCases(0);
        submission.setTotalCases(cases.size());
        submission.setCreatedAt(LocalDateTime.now());
        submission.setUpdatedAt(LocalDateTime.now());
        submissions.insert(submission);

        savePendingAnswer(attempt, question, request.sourceSql());
        for (ExamSqlTestCase testCase : cases) {
            SqlSubmissionCase run = new SqlSubmissionCase();
            run.setSubmissionId(submission.getId());
            run.setTestCaseId(testCase.getId());
            run.setSortNo(testCase.getSortNo());
            run.setStatus("QUEUED");
            run.setPassed(false);
            run.setAwardedScore(0);
            run.setCreatedAt(LocalDateTime.now());
            run.setUpdatedAt(LocalDateTime.now());
            submissionCases.insert(run);
        }
        return view(submission);
    }

    public SqlSubmissionView latestForStudent(Long attemptId, Long paperQuestionId, UserPrincipal user) {
        ExamAttempt attempt = attempts.selectById(attemptId);
        if (attempt == null || !Objects.equals(attempt.getUserId(), user.getId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "答卷不存在");
        PaperQuestion question = paperQuestions.selectById(paperQuestionId);
        Exam exam = exams.selectById(attempt.getExamId());
        if (question == null || exam == null || !"SQL".equals(question.getSnapshotType())
                || !Objects.equals(question.getPaperId(), exam.getPaperId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "SQL 题目不存在");
        SqlSubmission latest = latestSubmission(attemptId, paperQuestionId);
        return latest == null ? null : view(latest);
    }

    public SqlSubmissionView detail(Long submissionId, UserPrincipal user) {
        SqlSubmission submission = submissions.selectById(submissionId);
        if (submission == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "SQL 提交记录不存在");
        if ("STUDENT".equals(user.getRole())) {
            if (!Objects.equals(submission.getUserId(), user.getId()))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权查看该 SQL 提交记录");
        } else {
            ExamAttempt attempt = attempts.selectById(submission.getAttemptId());
            if (attempt == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "答卷不存在");
            examAccess.requireManageAccess(attempt.getExamId(), user);
        }
        return view(submission);
    }

    public List<Map<String,Object>> caseDetails(Long submissionId, UserPrincipal user) {
        SqlSubmission submission = submissions.selectById(submissionId);
        if (submission == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "SQL 提交记录不存在");
        ExamAttempt attempt = attempts.selectById(submission.getAttemptId());
        if (attempt == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "答卷不存在");
        examAccess.requireManageAccess(attempt.getExamId(), user);
        List<Map<String,Object>> result = new ArrayList<>();
        for (SqlSubmissionCase run : submissionCases.selectList(new LambdaQueryWrapper<SqlSubmissionCase>()
                .eq(SqlSubmissionCase::getSubmissionId, submissionId).orderByAsc(SqlSubmissionCase::getSortNo))) {
            ExamSqlTestCase test = testCases.selectById(run.getTestCaseId());
            Map<String,Object> item = new LinkedHashMap<>();
            item.put("sortNo", run.getSortNo());
            item.put("status", run.getStatus());
            item.put("passed", run.getPassed());
            item.put("actualResultJson", run.getActualResultJson());
            item.put("errorMessage", run.getErrorMessage());
            item.put("elapsedMs", run.getElapsedMs());
            item.put("expectedResultJson", test == null ? null : test.getExpectedResultJson());
            item.put("hidden", test == null ? true : test.getHidden());
            result.add(item);
        }
        return result;
    }

    /** Processes a bounded queue on the isolated SQL Lab service. One submission per call. */
    private final String queueWorkerId = UUID.randomUUID().toString();

    public void processPendingSubmissions() {
        if (submissions.claimNext(queueWorkerId, 300) == 0) return;
        SqlSubmission submission = submissions.findClaimed(queueWorkerId);
        if (submission == null) return;
        try {
            processClaimedSubmission(submission);
            submissions.releaseLease(submission.getId(), queueWorkerId);
        } catch (RuntimeException ex) {
            submissions.recordQueueError(submission.getId(), queueWorkerId,
                    "SQL evaluation worker interrupted; task will be reclaimed after lease expiry");
        }
    }

    private void processClaimedSubmission(SqlSubmission submission) {
        List<SqlSubmissionCase> cases = submissionCases.selectList(new LambdaQueryWrapper<SqlSubmissionCase>()
                .eq(SqlSubmissionCase::getSubmissionId, submission.getId())
                .in(SqlSubmissionCase::getStatus, List.of("QUEUED", "PROCESSING"))
                .orderByAsc(SqlSubmissionCase::getSortNo));
        boolean infrastructureFailure = false;
        for (SqlSubmissionCase run : cases) {
            submissions.renewLease(submission.getId(), queueWorkerId, 300);
            run.setStatus("PROCESSING");
            run.setUpdatedAt(LocalDateTime.now());
            submissionCases.updateById(run);
            ExamSqlTestCase test = testCases.selectById(run.getTestCaseId());
            if (test == null) {
                run.setStatus("EXECUTION_ERROR");
                run.setErrorMessage("试卷测试点快照不存在");
                infrastructureFailure = true;
            } else {
                try {
                    SqlSandboxService.EvaluationResult outcome = sandbox.evaluate(
                            test.getSetupSql(), submission.getSourceSql(),
                            test.getValidationSql(), test.getExpectedResultJson());
                    run.setPassed(outcome.passed());
                    run.setStatus(outcome.passed() ? "ACCEPTED" :
                            (outcome.errorMessage() == null ? "WRONG_ANSWER" : "SQL_ERROR"));
                    run.setActualResultJson(outcome.actualResultJson());
                    run.setErrorMessage(clip(outcome.errorMessage()));
                    run.setElapsedMs(outcome.elapsedMs());
                } catch (RuntimeException ex) {
                    run.setPassed(false);
                    run.setStatus("EXECUTION_ERROR");
                    run.setErrorMessage("独立评测数据库暂不可用，请联系管理员");
                    infrastructureFailure = true;
                }
            }
            run.setUpdatedAt(LocalDateTime.now());
            submissionCases.updateById(run);
        }
        finishSubmission(submissions.selectById(submission.getId()), infrastructureFailure);
    }

    private void finishSubmission(SqlSubmission submission, boolean infrastructureFailure) {
        if (submission == null || TERMINAL.contains(submission.getStatus())) return;
        List<SqlSubmissionCase> runs = submissionCases.selectList(new LambdaQueryWrapper<SqlSubmissionCase>()
                .eq(SqlSubmissionCase::getSubmissionId, submission.getId())
                .orderByAsc(SqlSubmissionCase::getSortNo));
        List<Integer> weights = new ArrayList<>();
        for (SqlSubmissionCase run : runs) {
            ExamSqlTestCase test = testCases.selectById(run.getTestCaseId());
            weights.add(test == null || test.getWeight() == null ? 1 : test.getWeight());
        }
        List<Integer> points = ProgramEvaluationRules.allocatePoints(weights,
                submission.getMaxScore() == null ? 0 : submission.getMaxScore());
        int score = 0, passed = 0;
        for (int i = 0; i < runs.size(); i++) {
            SqlSubmissionCase run = runs.get(i);
            int awarded = Boolean.TRUE.equals(run.getPassed()) ? points.get(i) : 0;
            run.setAwardedScore(awarded);
            run.setUpdatedAt(LocalDateTime.now());
            submissionCases.updateById(run);
            if (Boolean.TRUE.equals(run.getPassed())) passed++;
            score += awarded;
        }
        submission.setScore(score);
        submission.setPassedCases(passed);
        submission.setTotalCases(runs.size());
        submission.setStatus(infrastructureFailure ? "FAILED" : "GRADED");
        submission.setUpdatedAt(LocalDateTime.now());
        submissions.updateById(submission);
        applyScoreToAnswer(submission);
    }

    private void applyScoreToAnswer(SqlSubmission submission) {
        SqlSubmission latest = latestSubmission(submission.getAttemptId(), submission.getPaperQuestionId());
        if (latest == null || !Objects.equals(latest.getId(), submission.getId())) return;
        ExamAnswer answer = answerFor(submission.getAttemptId(), submission.getPaperQuestionId());
        if (answer == null) {
            answer = new ExamAnswer();
            answer.setAttemptId(submission.getAttemptId());
            answer.setPaperQuestionId(submission.getPaperQuestionId());
        }
        answer.setAnswerText(submission.getSourceSql());
        answer.setScore(submission.getScore() == null ? 0 : submission.getScore());
        answer.setManualPending(false);
        if (answer.getId() == null) answers.insert(answer);
        else answers.updateById(answer);
        completeAttemptIfReady(submission.getAttemptId());
    }

    private void savePendingAnswer(ExamAttempt attempt, PaperQuestion question, String sourceSql) {
        ExamAnswer answer = answerFor(attempt.getId(), question.getId());
        if (answer == null) {
            answer = new ExamAnswer();
            answer.setAttemptId(attempt.getId());
            answer.setPaperQuestionId(question.getId());
        }
        answer.setAnswerText(sourceSql);
        answer.setScore(0);
        answer.setCorrect(null);
        answer.setManualPending(true);
        if (answer.getId() == null) answers.insert(answer);
        else answers.updateById(answer);
    }

    private void completeAttemptIfReady(Long attemptId) {
        ExamAttempt attempt = attempts.selectById(attemptId);
        if (attempt == null || attempt.getSubmittedAt() == null || "IN_PROGRESS".equals(attempt.getStatus())) return;
        long pending = answers.selectCount(new LambdaQueryWrapper<ExamAnswer>()
                .eq(ExamAnswer::getAttemptId, attemptId).eq(ExamAnswer::getManualPending, true));
        if (pending > 0) return;
        int total = answers.selectList(new LambdaQueryWrapper<ExamAnswer>()
                        .eq(ExamAnswer::getAttemptId, attemptId))
                .stream().mapToInt(a -> a.getScore() == null ? 0 : a.getScore()).sum();
        attempt.setFinalScore(total);
        attempt.setStatus("GRADED");
        attempts.updateById(attempt);
    }

    private SqlSubmission latestSubmission(Long attemptId, Long paperQuestionId) {
        return submissions.selectOne(new LambdaQueryWrapper<SqlSubmission>()
                .eq(SqlSubmission::getAttemptId, attemptId)
                .eq(SqlSubmission::getPaperQuestionId, paperQuestionId)
                .orderByDesc(SqlSubmission::getId).last("LIMIT 1"));
    }

    private ExamAnswer answerFor(Long attemptId, Long paperQuestionId) {
        return answers.selectOne(new LambdaQueryWrapper<ExamAnswer>()
                .eq(ExamAnswer::getAttemptId, attemptId)
                .eq(ExamAnswer::getPaperQuestionId, paperQuestionId).last("LIMIT 1"));
    }

    private void ensureWithinTime(ExamAttempt attempt, Exam exam) {
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(attempt.getStartedAt().plusMinutes(exam.getDurationMinutes()).plusSeconds(30))
                || now.isAfter(exam.getEndTime().plusSeconds(30)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "考试时间已结束");
    }

    private SqlSubmissionView view(SqlSubmission item) {
        return new SqlSubmissionView(item.getId(), item.getStatus(), item.getScore(), item.getMaxScore(),
                item.getPassedCases(), item.getTotalCases(), item.getCreatedAt(), item.getUpdatedAt());
    }

    private String clip(String value) {
        return value == null || value.length() <= 1200 ? value : value.substring(0, 1200);
    }
}
