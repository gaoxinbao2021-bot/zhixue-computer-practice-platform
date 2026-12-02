package cn.zhixue.platform.schedule;

import cn.zhixue.platform.service.ProgramEvaluationService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Polls Judge0 asynchronously and writes completed program scores back to exam answers. */
@Component
public class ProgramEvaluationScheduler {
    private final ProgramEvaluationService evaluations;

    public ProgramEvaluationScheduler(ProgramEvaluationService evaluations) {
        this.evaluations = evaluations;
    }

    @Scheduled(fixedDelayString = "${app.program-evaluation.poll-delay-ms:2000}",
            initialDelayString = "${app.program-evaluation.initial-delay-ms:5000}")
    public void pollJudge0Results() {
        evaluations.pollPendingSubmissions();
    }
}
