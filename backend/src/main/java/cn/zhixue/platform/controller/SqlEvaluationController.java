package cn.zhixue.platform.controller;

import cn.zhixue.platform.dto.SqlDtos.*;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.SqlEvaluationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class SqlEvaluationController {
    private final SqlEvaluationService evaluations;

    public SqlEvaluationController(SqlEvaluationService evaluations) {
        this.evaluations = evaluations;
    }

    @PostMapping("/attempts/{attemptId}/sql-submissions")
    @PreAuthorize("hasRole('STUDENT')")
    public SqlSubmissionView submit(@PathVariable Long attemptId,
            @Valid @RequestBody SqlSubmissionRequest request,
            @AuthenticationPrincipal UserPrincipal user) {
        return evaluations.submit(attemptId, request, user);
    }

    @GetMapping("/attempts/{attemptId}/sql-submissions/latest")
    @PreAuthorize("hasRole('STUDENT')")
    public SqlSubmissionView latest(@PathVariable Long attemptId, @RequestParam Long paperQuestionId,
            @AuthenticationPrincipal UserPrincipal user) {
        return evaluations.latestForStudent(attemptId, paperQuestionId, user);
    }

    @GetMapping("/sql-submissions/{submissionId}")
    public SqlSubmissionView detail(@PathVariable Long submissionId,
            @AuthenticationPrincipal UserPrincipal user) {
        return evaluations.detail(submissionId, user);
    }

    @GetMapping("/sql-submissions/{submissionId}/cases")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public List<Map<String,Object>> cases(@PathVariable Long submissionId,
            @AuthenticationPrincipal UserPrincipal user) {
        return evaluations.caseDetails(submissionId, user);
    }
}
