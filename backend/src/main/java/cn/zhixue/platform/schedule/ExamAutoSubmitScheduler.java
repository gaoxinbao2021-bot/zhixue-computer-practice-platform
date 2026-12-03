package cn.zhixue.platform.schedule;

import cn.zhixue.platform.entity.*;
import cn.zhixue.platform.mapper.*;
import cn.zhixue.platform.service.ObjectiveAnswerMatcher;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 自动收卷超过个人答题时长或考试结束时间的答卷。
 * 当前版本为单后端实例的调度实现；多实例部署应增加分布式锁/行级锁。
 */
@Component
public class ExamAutoSubmitScheduler {
    private final ExamMapper exams;
    private final ExamAttemptMapper attempts;
    private final PaperQuestionMapper paperQuestions;
    private final ExamAnswerMapper answers;
    private final ObjectiveAnswerMatcher matcher;
    private final ProgramSubmissionMapper programSubmissions;
    private final SqlSubmissionMapper sqlSubmissions;
    private final CommandSubmissionMapper commandSubmissions;

    public ExamAutoSubmitScheduler(ExamMapper exams, ExamAttemptMapper attempts,
            PaperQuestionMapper paperQuestions, ExamAnswerMapper answers, ObjectiveAnswerMatcher matcher,
            ProgramSubmissionMapper programSubmissions, SqlSubmissionMapper sqlSubmissions, CommandSubmissionMapper commandSubmissions) {
        this.exams = exams;
        this.attempts = attempts;
        this.paperQuestions = paperQuestions;
        this.answers = answers;
        this.matcher = matcher;
        this.programSubmissions = programSubmissions;
        this.sqlSubmissions = sqlSubmissions;
        this.commandSubmissions = commandSubmissions;
    }

    @Scheduled(fixedDelayString = "${app.exam.auto-submit-delay-ms:30000}",
            initialDelayString = "${app.exam.auto-submit-initial-delay-ms:15000}")
    @Transactional
    public void submitExpiredAttempts() {
        LocalDateTime now = LocalDateTime.now();
        List<ExamAttempt> active = attempts.selectList(
                new LambdaQueryWrapper<ExamAttempt>().eq(ExamAttempt::getStatus, "IN_PROGRESS"));
        for (ExamAttempt attempt : active) {
            Exam exam = exams.selectById(attempt.getExamId());
            if (exam == null || attempt.getStartedAt() == null) continue;

            LocalDateTime deadline = attempt.getStartedAt().plusMinutes(exam.getDurationMinutes());
            if (exam.getEndTime() != null && exam.getEndTime().isBefore(deadline)) deadline = exam.getEndTime();
            if (now.isBefore(deadline)) continue;

            ExamAttempt current = attempts.selectById(attempt.getId());
            if (current == null || !"IN_PROGRESS".equals(current.getStatus())) continue;

            List<PaperQuestion> items = paperQuestions.selectList(
                    new LambdaQueryWrapper<PaperQuestion>()
                            .eq(PaperQuestion::getPaperId, exam.getPaperId())
                            .orderByAsc(PaperQuestion::getSortNo));
            Map<Long, ExamAnswer> saved = new HashMap<>();
            for (ExamAnswer answer : answers.selectList(
                    new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId, current.getId()))) {
                saved.put(answer.getPaperQuestionId(), answer);
            }

            int objectiveScore = 0;
            boolean manualPending = false;
            for (PaperQuestion item : items) {
                ExamAnswer answer = saved.get(item.getId());
                if (answer == null) {
                    answer = new ExamAnswer();
                    answer.setAttemptId(current.getId());
                    answer.setPaperQuestionId(item.getId());
                }
                String submitted = answer.getAnswerText();
                if (matcher.isObjective(item.getSnapshotType())) {
                    boolean correct = matcher.matches(submitted, item.getSnapshotAnswerJson(), item.getSnapshotType());
                    int score = correct ? item.getScore() : 0;
                    answer.setCorrect(correct);
                    answer.setScore(score);
                    answer.setManualPending(false);
                    objectiveScore += score;
                } else if ("PROGRAM".equals(item.getSnapshotType())) {
                    ProgramSubmission latest = programSubmissions.selectOne(new LambdaQueryWrapper<ProgramSubmission>()
                            .eq(ProgramSubmission::getAttemptId, current.getId())
                            .eq(ProgramSubmission::getPaperQuestionId, item.getId())
                            .orderByDesc(ProgramSubmission::getId).last("LIMIT 1"));
                    if (latest == null) {
                        answer.setScore(0);
                        answer.setManualPending(false);
                    } else if ("GRADED".equals(latest.getStatus()) || "FAILED".equals(latest.getStatus())) {
                        answer.setScore(latest.getScore() == null ? 0 : latest.getScore());
                        answer.setManualPending(false);
                        objectiveScore += answer.getScore();
                    } else {
                        answer.setScore(0);
                        answer.setManualPending(true);
                        manualPending = true;
                    }
                    answer.setCorrect(null);
                } else if ("SQL".equals(item.getSnapshotType())) {
                    SqlSubmission latest = sqlSubmissions.selectOne(new LambdaQueryWrapper<SqlSubmission>()
                            .eq(SqlSubmission::getAttemptId, current.getId())
                            .eq(SqlSubmission::getPaperQuestionId, item.getId())
                            .orderByDesc(SqlSubmission::getId).last("LIMIT 1"));
                    if (latest == null) {
                        answer.setScore(0);
                        answer.setManualPending(false);
                    } else if ("GRADED".equals(latest.getStatus()) || "FAILED".equals(latest.getStatus())) {
                        answer.setScore(latest.getScore() == null ? 0 : latest.getScore());
                        answer.setManualPending(false);
                        objectiveScore += answer.getScore();
                    } else {
                        answer.setScore(0);
                        answer.setManualPending(true);
                        manualPending = true;
                    }
                    answer.setCorrect(null);
                } else if ("COMMAND".equals(item.getSnapshotType())) {
                    CommandSubmission latest=commandSubmissions.selectOne(new LambdaQueryWrapper<CommandSubmission>().eq(CommandSubmission::getAttemptId,current.getId()).eq(CommandSubmission::getPaperQuestionId,item.getId()).orderByDesc(CommandSubmission::getId).last("LIMIT 1"));
                    if(latest==null){answer.setScore(0);answer.setManualPending(false);}
                    else if("GRADED".equals(latest.getStatus())||"FAILED".equals(latest.getStatus())){answer.setScore(latest.getScore()==null?0:latest.getScore());answer.setManualPending(false);objectiveScore+=answer.getScore();}
                    else{answer.setScore(0);answer.setManualPending(true);manualPending=true;}
                    answer.setCorrect(null);
                } else {answer.setCorrect(null);answer.setScore(0);answer.setManualPending(true);manualPending=true;}
                if (answer.getId() == null) answers.insert(answer);
                else answers.updateById(answer);
            }

            current.setObjectiveScore(objectiveScore);
            current.setFinalScore(objectiveScore);
            current.setSubmittedAt(now);
            current.setStatus(manualPending ? "PENDING_REVIEW" : "GRADED");
            attempts.updateById(current);
        }
    }
}