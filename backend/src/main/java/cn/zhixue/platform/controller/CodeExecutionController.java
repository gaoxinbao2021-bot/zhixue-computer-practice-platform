package cn.zhixue.platform.controller;

import cn.zhixue.platform.dto.CodeDtos.*;
import cn.zhixue.platform.entity.CodeSubmission;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.Judge0ExecutionService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/code")
public class CodeExecutionController {
    private final Judge0ExecutionService executionService;
    public CodeExecutionController(Judge0ExecutionService executionService) {
        this.executionService = executionService;
    }

    @GetMapping("/languages")
    public List<LanguageView> languages() {
        return executionService.languages();
    }

    @PostMapping("/submissions")
    public RunResponse submit(@Valid @RequestBody RunRequest request,
                              @AuthenticationPrincipal UserPrincipal user) {
        return executionService.submit(request, user);
    }

    @GetMapping("/submissions/{id}")
    public ResultView result(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal user) {
        return executionService.result(id, user);
    }

    @GetMapping("/history")
    public List<CodeSubmission> history(@AuthenticationPrincipal UserPrincipal user) {
        return executionService.history(user);
    }
}