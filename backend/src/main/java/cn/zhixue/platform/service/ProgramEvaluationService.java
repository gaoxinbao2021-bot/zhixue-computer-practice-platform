package cn.zhixue.platform.service;

import cn.zhixue.platform.config.Judge0Properties;
import cn.zhixue.platform.dto.ProgramDtos.ProgramSubmissionRequest;
import cn.zhixue.platform.dto.ProgramDtos.ProgramSubmissionView;
import cn.zhixue.platform.entity.*;
import cn.zhixue.platform.mapper.*;
import cn.zhixue.platform.security.UserPrincipal;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Orchestrates isolated Judge0 runs for each immutable paper test case and writes
 * the weighted result back to exam_student_answer when all cases have completed.
 */
@Service
public class ProgramEvaluationService {
    private static final Set<String> TERMINAL_SUBMISSION_STATES = Set.of("GRADED", "FAILED");
    private static final Set<String> PENDING_CASE_STATES = Set.of("SUBMITTED", "PROCESSING");

    private final ProgramSubmissionMapper submissions;
    private final ProgramSubmissionCaseMapper submissionCases;
    private final ExamProgramTestCaseMapper testCases;
    private final PaperQuestionMapper paperQuestions;
    private final ExamAttemptMapper attempts;
    private final ExamMapper exams;
    private final ExamAnswerMapper answers;
    private final Judge0ExecutionService judge0;
    private final Judge0Properties judge0Properties;
    private final ExamAccessService examAccess;

    public ProgramEvaluationService(ProgramSubmissionMapper submissions,
            ProgramSubmissionCaseMapper submissionCases,
            ExamProgramTestCaseMapper testCases,
            PaperQuestionMapper paperQuestions,
            ExamAttemptMapper attempts, ExamMapper exams, ExamAnswerMapper answers,
            Judge0ExecutionService judge0, Judge0Properties judge0Properties,
            ExamAccessService examAccess) {
        this.submissions = submissions;
        this.submissionCases = submissionCases;
        this.testCases = testCases;
        this.paperQuestions = paperQuestions;
        this.attempts = attempts;
        this.exams = exams;
        this.answers = answers;
        this.judge0 = judge0;
        this.judge0Properties = judge0Properties;
        this.examAccess = examAccess;
    }

    public ProgramSubmissionView submit(Long attemptId, ProgramSubmissionRequest request, UserPrincipal user) {
        ExamAttempt attempt = attempts.selectById(attemptId);
        if (attempt == null || !Objects.equals(attempt.getUserId(), user.getId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "答卷不存在");
        if (!"IN_PROGRESS".equals(attempt.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "答卷已提交，不能再提交程序代码");
        Exam exam = exams.selectById(attempt.getExamId());
        if (exam == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "考试不存在");
        ensureWithinTime(attempt, exam);

        PaperQuestion paperQuestion = paperQuestions.selectById(request.paperQuestionId());
        if (paperQuestion == null || !"PROGRAM".equals(paperQuestion.getSnapshotType())
                || !belongsToExam(paperQuestion, exam))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该题目不是本场考试中的程序设计题");
        if (request.sourceCode().length() > judge0Properties.getMaxSourceChars())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "源代码超过允许长度");
        if (!judge0.isLanguageConfigured(request.language()))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "该编程语言尚未在学校的 Judge0 执行节点配置");

        List<ExamProgramTestCase> cases = testCases.selectList(new LambdaQueryWrapper<ExamProgramTestCase>()
                .eq(ExamProgramTestCase::getPaperQuestionId, paperQuestion.getId())
                .orderByAsc(ExamProgramTestCase::getSortNo));
        if (cases.isEmpty())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该程序设计题没有已发布的测试点，请联系教师检查试卷");

        String language = request.language().trim().toLowerCase(Locale.ROOT);
        ProgramSubmission submission = new ProgramSubmission();
        submission.setAttemptId(attemptId);
        submission.setPaperQuestionId(paperQuestion.getId());
        submission.setUserId(user.getId());
        submission.setLanguage(language);
        submission.setSourceCode(request.sourceCode());
        submission.setStatus("QUEUED");
        submission.setScore(0);
        submission.setMaxScore(paperQuestion.getScore());
        submission.setPassedCases(0);
        submission.setTotalCases(cases.size());
        submission.setCreatedAt(LocalDateTime.now());
        submission.setUpdatedAt(LocalDateTime.now());
        submissions.insert(submission);

        savePendingAnswer(attempt, paperQuestion, request.sourceCode());
        for (ExamProgramTestCase testCase : cases) {
            ProgramSubmissionCase run = new ProgramSubmissionCase();
            run.setSubmissionId(submission.getId());
            run.setTestCaseId(testCase.getId());
            run.setSortNo(testCase.getSortNo());
            run.setStatus("SUBMISSION_PENDING");
            run.setPassed(false);
            run.setAwardedScore(0);
            run.setCreatedAt(LocalDateTime.now());
            run.setUpdatedAt(LocalDateTime.now());
            submissionCases.insert(run);
            try {
                String token = judge0.submitEvaluationCase(language, request.sourceCode(),
                        testCase.getInputText() == null ? "" : testCase.getInputText());
                run.setJudgeToken(token);
                run.setStatus("SUBMITTED");
            } catch (RuntimeException ex) {
                // Do not expose execution-node details or credentials to the student.
                run.setStatus("SUBMISSION_ERROR");
                run.setStderr("执行节点未能接收该测试点");
            }
            run.setUpdatedAt(LocalDateTime.now());
            submissionCases.updateById(run);
        }

        long pending = submissionCases.selectCount(new LambdaQueryWrapper<ProgramSubmissionCase>()
                .eq(ProgramSubmissionCase::getSubmissionId, submission.getId())
                .in(ProgramSubmissionCase::getStatus, PENDING_CASE_STATES));
        if (pending == 0) finishSubmission(submission);
        else refreshSubmissionState(submission, "QUEUED");
        return view(submissions.selectById(submission.getId()));
    }

    public ProgramSubmissionView latestForStudent(Long attemptId, Long paperQuestionId, UserPrincipal user) {
        ExamAttempt attempt = attempts.selectById(attemptId);
        if (attempt == null || !Objects.equals(attempt.getUserId(), user.getId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "答卷不存在");
        PaperQuestion question = paperQuestions.selectById(paperQuestionId);
        Exam exam = exams.selectById(attempt.getExamId());
        if (question == null || exam == null || !belongsToExam(question, exam)
                || !"PROGRAM".equals(question.getSnapshotType()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "程序设计题不存在");
        ProgramSubmission latest = latestSubmission(attemptId, paperQuestionId);
        return latest == null ? null : view(latest);
    }

    public ProgramSubmissionView detail(Long submissionId, UserPrincipal user) {
        ProgramSubmission submission = submissions.selectById(submissionId);
        if (submission == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "程序提交记录不存在");
        if (user == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if ("STUDENT".equals(user.getRole())) {
            if (!Objects.equals(submission.getUserId(), user.getId()))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权查看该程序提交记录");
        } else {
            ExamAttempt attempt = attempts.selectById(submission.getAttemptId());
            if (attempt == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "答卷不存在");
            examAccess.requireManageAccess(attempt.getExamId(), user);
        }
        return view(submission);
    }

    /** Called by the scheduler. Each case is polled independently so transient failures can retry. */
    private final String queueWorkerId = UUID.randomUUID().toString();

    public void pollPendingSubmissions() {
        for (int i = 0; i < 50; i++) {
            if (submissions.claimNext(queueWorkerId, 60) == 0) return;
            ProgramSubmission submission = submissions.findClaimed(queueWorkerId);
            if (submission == null) return;
            try {
                pollClaimedSubmission(submission);
                submissions.releaseLease(submission.getId(), queueWorkerId);
            } catch (RuntimeException ex) {
                submissions.recordQueueError(submission.getId(), queueWorkerId,
                        "Judge0 polling interrupted; the task will be reclaimed after lease expiry");
                return;
            }
        }
    }

    private void pollClaimedSubmission(ProgramSubmission submission) {
        List<ProgramSubmissionCase> cases = submissionCases.selectList(new LambdaQueryWrapper<ProgramSubmissionCase>()
                .eq(ProgramSubmissionCase::getSubmissionId, submission.getId())
                .in(ProgramSubmissionCase::getStatus, PENDING_CASE_STATES)
                .orderByAsc(ProgramSubmissionCase::getSortNo));
        for (ProgramSubmissionCase run : cases) {
            submissions.renewLease(submission.getId(), queueWorkerId, 60);
            try {
                Map<String, Object> result = judge0.evaluationResult(run.getJudgeToken());
                Integer statusId = statusId(result.get("status"));
                if (statusId == null || statusId <= 2) {
                    run.setStatus("PROCESSING");
                    run.setUpdatedAt(LocalDateTime.now());
                    submissionCases.updateById(run);
                    continue;
                }
                String stdout = stringValue(result.get("stdout"));
                String stderr = clip(stringValue(result.get("stderr")));
                String compileOutput = clip(stringValue(result.get("compile_output")));
                Integer exitCode = integerValue(result.get("exit_code"));
                ExamProgramTestCase expected = testCases.selectById(run.getTestCaseId());
                boolean passed = statusId == 3 && (exitCode == null || exitCode == 0)
                        && (compileOutput == null || compileOutput.isBlank())
                        && expected != null
                        && ProgramEvaluationRules.normalizeOutput(stdout)
                            .equals(ProgramEvaluationRules.normalizeOutput(expected.getExpectedOutput()));
                run.setPassed(passed);
                run.setStatus(caseStatus(statusId, passed));
                run.setActualOutput(clip(stdout));
                run.setStderr(stderr);
                run.setCompileOutput(compileOutput);
                run.setExecutionTime(decimalValue(result.get("time")));
                run.setMemoryKb(integerValue(result.get("memory")));
                run.setUpdatedAt(LocalDateTime.now());
                submissionCases.updateById(run);
            } catch (RuntimeException ex) {
                submissions.recordQueueError(submission.getId(), queueWorkerId,
                        "Judge0 result polling temporarily failed");
            }
        }
        long stillPending = submissionCases.selectCount(new LambdaQueryWrapper<ProgramSubmissionCase>()
                .eq(ProgramSubmissionCase::getSubmissionId, submission.getId())
                .in(ProgramSubmissionCase::getStatus, PENDING_CASE_STATES));
        if (stillPending == 0) finishSubmission(submissions.selectById(submission.getId()));
        else refreshSubmissionState(submission, "RUNNING");
    }

    private void finishSubmission(ProgramSubmission submission) {
        if (submission == null || TERMINAL_SUBMISSION_STATES.contains(submission.getStatus())) return;
        List<ProgramSubmissionCase> runs = submissionCases.selectList(new LambdaQueryWrapper<ProgramSubmissionCase>()
                .eq(ProgramSubmissionCase::getSubmissionId, submission.getId())
                .orderByAsc(ProgramSubmissionCase::getSortNo));
        List<Integer> weights = new ArrayList<>();
        for (ProgramSubmissionCase run : runs) {
            ExamProgramTestCase testCase = testCases.selectById(run.getTestCaseId());
            int weight = testCase == null || testCase.getWeight() == null ? 1 : testCase.getWeight();
            weights.add(weight);
        }
        List<Integer> points = ProgramEvaluationRules.allocatePoints(weights,
                submission.getMaxScore() == null ? 0 : submission.getMaxScore());
        int score = 0;
        int passed = 0;
        for (int i = 0; i < runs.size(); i++) {
            ProgramSubmissionCase run = runs.get(i);
            int value = Boolean.TRUE.equals(run.getPassed()) ? points.get(i) : 0;
            run.setAwardedScore(value);
            run.setUpdatedAt(LocalDateTime.now());
            submissionCases.updateById(run);
            if (Boolean.TRUE.equals(run.getPassed())) passed++;
            score += value;
        }
        submission.setScore(score);
        submission.setPassedCases(passed);
        submission.setTotalCases(runs.size());
        submission.setStatus("GRADED");
        submission.setUpdatedAt(LocalDateTime.now());
        submissions.updateById(submission);
        applyCompletedScoreToAnswer(submission);
    }

    private void applyCompletedScoreToAnswer(ProgramSubmission submission) {
        ProgramSubmission latest = latestSubmission(submission.getAttemptId(), submission.getPaperQuestionId());
        if (latest == null || !Objects.equals(latest.getId(), submission.getId())) return;
        ExamAnswer answer = answerFor(submission.getAttemptId(), submission.getPaperQuestionId());
        if (answer == null) {
            answer = new ExamAnswer();
            answer.setAttemptId(submission.getAttemptId());
            answer.setPaperQuestionId(submission.getPaperQuestionId());
        }
        answer.setAnswerText(submission.getSourceCode());
        answer.setScore(submission.getScore() == null ? 0 : submission.getScore());
        answer.setManualPending(false);
        if (answer.getId() == null) answers.insert(answer);
        else answers.updateById(answer);
        completeAttemptIfReady(submission.getAttemptId());
    }

    private void savePendingAnswer(ExamAttempt attempt, PaperQuestion question, String sourceCode) {
        ExamAnswer answer = answerFor(attempt.getId(), question.getId());
        if (answer == null) {
            answer = new ExamAnswer();
            answer.setAttemptId(attempt.getId());
            answer.setPaperQuestionId(question.getId());
        }
        answer.setAnswerText(sourceCode);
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
                .eq(ExamAnswer::getAttemptId, attemptId)
                .eq(ExamAnswer::getManualPending, true));
        if (pending > 0) return;
        int total = answers.selectList(new LambdaQueryWrapper<ExamAnswer>()
                        .eq(ExamAnswer::getAttemptId, attemptId))
                .stream().mapToInt(a -> a.getScore() == null ? 0 : a.getScore()).sum();
        attempt.setFinalScore(total);
        attempt.setStatus("GRADED");
        attempts.updateById(attempt);
    }

    private void refreshSubmissionState(ProgramSubmission submission, String state) {
        if (submission == null || TERMINAL_SUBMISSION_STATES.contains(submission.getStatus())) return;
        submission.setStatus(state);
        submission.setUpdatedAt(LocalDateTime.now());
        submissions.updateById(submission);
    }

    private ProgramSubmission latestSubmission(Long attemptId, Long paperQuestionId) {
        return submissions.selectOne(new LambdaQueryWrapper<ProgramSubmission>()
                .eq(ProgramSubmission::getAttemptId, attemptId)
                .eq(ProgramSubmission::getPaperQuestionId, paperQuestionId)
                .orderByDesc(ProgramSubmission::getId).last("LIMIT 1"));
    }

    private ExamAnswer answerFor(Long attemptId, Long paperQuestionId) {
        return answers.selectOne(new LambdaQueryWrapper<ExamAnswer>()
                .eq(ExamAnswer::getAttemptId, attemptId)
                .eq(ExamAnswer::getPaperQuestionId, paperQuestionId).last("LIMIT 1"));
    }

    private boolean belongsToExam(PaperQuestion question, Exam exam) {
        return question.getPaperId() != null && Objects.equals(question.getPaperId(), exam.getPaperId());
    }

    private void ensureWithinTime(ExamAttempt attempt, Exam exam) {
        LocalDateTime now = LocalDateTime.now();
        if (attempt.getStartedAt() == null
                || now.isAfter(attempt.getStartedAt().plusMinutes(exam.getDurationMinutes()).plusSeconds(30))
                || (exam.getEndTime() != null && now.isAfter(exam.getEndTime().plusSeconds(30))))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "考试时间已结束");
    }

    private ProgramSubmissionView view(ProgramSubmission item) {
        return new ProgramSubmissionView(item.getId(), item.getStatus(), item.getLanguage(),
                item.getScore(), item.getMaxScore(), item.getPassedCases(), item.getTotalCases(),
                item.getCreatedAt(), item.getUpdatedAt());
    }

    private Integer statusId(Object status) {
        if (status instanceof Map<?, ?> map) return integerValue(map.get("id"));
        return null;
    }

    private String caseStatus(Integer id, boolean passed) {
        if (passed) return "ACCEPTED";
        if (id == 3 || id == 4) return "WRONG_ANSWER";
        return switch (id) {
            case 4 -> "WRONG_ANSWER";
            case 5 -> "TIME_LIMIT_EXCEEDED";
            case 6 -> "COMPILATION_ERROR";
            case 7 -> "RUNTIME_ERROR";
            default -> "JUDGE_ERROR";
        };
    }

    private String clip(String value) {
        if (value == null || value.length() <= 20000) return value;
        return value.substring(0, 20000);
    }

    private String stringValue(Object value) {
        return value == null ? null : Objects.toString(value);
    }

    private Integer integerValue(Object value) {
        if (value == null) return null;
        try { return Integer.valueOf(value.toString()); }
        catch (NumberFormatException ignored) { return null; }
    }

    private Double decimalValue(Object value) {
        if (value == null) return null;
        try { return Double.valueOf(value.toString()); }
        catch (NumberFormatException ignored) { return null; }
    }
}
