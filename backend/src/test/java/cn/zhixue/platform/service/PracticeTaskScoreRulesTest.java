package cn.zhixue.platform.service;

import cn.zhixue.platform.entity.PracticeTask;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class PracticeTaskScoreRulesTest {
    private final PracticeTaskScoreRules rules = new PracticeTaskScoreRules();

    @Test
    void combinesProcessAndDeliverableScoresWithinSeparateCaps() {
        PracticeTask task = task(100, 40);
        assertEquals(87, rules.totalScore(task, 37, 50));
    }

    @Test
    void rejectsProcessScoreAboveConfiguredCap() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> rules.totalScore(task(100, 40), 41, 50));
        assertEquals(400, error.getStatusCode().value());
    }

    @Test
    void rejectsDeliverableScoreAboveRemainingCap() {
        assertThrows(ResponseStatusException.class,
                () -> rules.totalScore(task(100, 40), 35, 61));
    }

    @Test
    void rejectsNegativeScores() {
        assertThrows(ResponseStatusException.class,
                () -> rules.totalScore(task(100, 40), 10, -1));
    }

    private PracticeTask task(int total, int processMax) {
        PracticeTask task = new PracticeTask();
        task.setTotalScore(total);
        task.setProcessMaxScore(processMax);
        return task;
    }
}