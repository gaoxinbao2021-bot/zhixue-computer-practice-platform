package cn.zhixue.platform.controller;

import cn.zhixue.platform.dto.ProgramDtos.ProgramSubmissionRequest;
import cn.zhixue.platform.dto.ProgramDtos.ProgramSubmissionView;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.ProgramEvaluationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ProgramEvaluationController {
    private final ProgramEvaluationService evaluations;

    public ProgramEvaluationController(ProgramEvaluationService evaluations) {
        this.evaluations = evaluations;
    }

    @PostMapping("/attempts/{attemptId}/program-submissions")
    @PreAuthorize("hasRole('STUDENT')")
    public ProgramSubmissionView submit(@PathVariable Long attemptId,
            @Valid @RequestBody ProgramSubmissionRequest request,
            @AuthenticationPrincipal UserPrincipal user) {
        return evaluations.submit(attemptId, request, user);
    }

    @GetMapping("/attempts/{attemptId}/program-submissions/latest")
    @PreAuthorize("hasRole('STUDENT')")
    public ProgramSubmissionView latest(@PathVariable Long attemptId,
            @RequestParam Long paperQuestionId,
            @AuthenticationPrincipal UserPrincipal user) {
        return evaluations.latestForStudent(attemptId, paperQuestionId, user);
    }

    @GetMapping("/program-submissions/{submissionId}")
    public ProgramSubmissionView detail(@PathVariable Long submissionId,
            @AuthenticationPrincipal UserPrincipal user) {
        return evaluations.detail(submissionId, user);
    }
}
