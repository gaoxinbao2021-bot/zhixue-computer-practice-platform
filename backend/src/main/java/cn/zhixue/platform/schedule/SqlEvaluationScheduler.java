package cn.zhixue.platform.schedule;

import cn.zhixue.platform.service.SqlEvaluationService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Processes SQL submissions using fresh least-privilege schemas on isolated MySQL Lab. */
@Component
public class SqlEvaluationScheduler {
    private final SqlEvaluationService evaluations;

    public SqlEvaluationScheduler(SqlEvaluationService evaluations) {
        this.evaluations = evaluations;
    }

    @Scheduled(fixedDelayString = "${app.sql-evaluation.poll-delay-ms:1500}",
            initialDelayString = "${app.sql-evaluation.initial-delay-ms:5000}")
    public void processQueue() {
        evaluations.processPendingSubmissions();
    }
}
