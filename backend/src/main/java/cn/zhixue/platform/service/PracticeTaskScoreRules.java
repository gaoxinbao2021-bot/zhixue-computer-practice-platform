package cn.zhixue.platform.service;

import cn.zhixue.platform.entity.PracticeTask;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Keeps process and deliverable scores within the teacher-defined task rubric. */
@Component
public class PracticeTaskScoreRules {
    public int totalScore(PracticeTask task, Integer processScore, Integer resultScore) {
        if (processScore == null || resultScore == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "过程分和成果分都必须填写");
        }
        int processMax = task.getProcessMaxScore() == null ? 0 : task.getProcessMaxScore();
        int totalMax = task.getTotalScore() == null ? 100 : task.getTotalScore();
        int resultMax = totalMax - processMax;
        if (processScore < 0 || processScore > processMax) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "过程分超出任务设置的上限");
        }
        if (resultScore < 0 || resultScore > resultMax) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "成果分超出任务设置的上限");
        }
        return processScore + resultScore;
    }
}