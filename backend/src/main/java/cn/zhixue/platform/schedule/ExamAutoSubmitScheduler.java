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
 * 收卷未主动交卷且已超过考试截止时间/个人答题时长的答卷。
 * 当前设计按单个后端实例运行；多实例部署时应增加分布式锁或数据库行锁。
 */
@Component
public class ExamAutoSubmitScheduler {
    private final ExamMapper exams;
    private final ExamAttemptMapper attempts;
    private final PaperQuestionMapper paperQuestions;
    private final ExamAnswerMapper answers;
    private final ObjectiveAnswerMatcher matcher;

    public ExamAutoSubmitScheduler(ExamMapper exams, ExamAttemptMapper attempts,
            PaperQuestionMapper paperQuestions, ExamAnswerMapper answers, ObjectiveAnswerMatcher matcher) {
        this.exams = exams;
        this.attempts = attempts;
        this.paperQuestions = paperQuestions;
        this.answers = answers;
        this.matcher = matcher;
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
            if (exam.getEndTime() != null && exam.getEndTime().isBefore(deadline)) {
                deadline = exam.getEndTime();
            }
            if (now.isBefore(deadline)) continue;

            // Re-read before changing to avoid processing an attempt submitted after the scan began.
            ExamAttempt current = attempts.selectById(attempt.getId());
            if (current == null || !"IN_PROGRESS".equals(current.getStatus())) continue;

            List<PaperQuestion> paperItems = paperQuestions.selectList(
                    new LambdaQueryWrapper<PaperQuestion>()
                            .eq(PaperQuestion::getPaperId, exam.getPaperId())
                            .orderByAsc(PaperQuestion::getSortNo));
            Map<Long, ExamAnswer> answerMap = new HashMap<>();
            for (ExamAnswer answer : answers.selectList(
                    new LambdaQueryWrapper<ExamAnswer>().eq(ExamAnswer::getAttemptId, current.getId()))) {
                answerMap.put(answer.getPaperQuestionId(), answer);
            }

            int objectiveScore = 0;
            boolean manualPending = false;
            for (PaperQuestion item : paperItems) {
                ExamAnswer answer = answerMap.get(item.getId());
                if (answer == null) {
                    answer = new ExamAnswer();
                    answer.setAttemptId(current.getId());
                    answer.setPaperQuestionId(item.getId());
                    answer.setScore(0);
                }
                String submitted = answer.getAnswerText();
                if (matcher.isObjective(item.getSnapshotType())) {
                    boolean correct = matcher.matches(submitted, item.getSnapshotAnswerJson(), item.getSnapshotType());
                    int score = correct ? item.getScore() : 0;
                    answer.setCorrect(correct);
                    answer.setScore(score);
                    answer.setManualPending(false);
                    objectiveScore += score;
                } else {
                    answer.setCorrect(null);
                    answer.setScore(0);
                    answer.setManualPending(true);
                    manualPending = true;
                }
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