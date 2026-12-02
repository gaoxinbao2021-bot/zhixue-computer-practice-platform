package cn.zhixue.platform.controller;

import cn.zhixue.platform.dto.MysqlLabDtos.*;
import cn.zhixue.platform.security.UserPrincipal;
import cn.zhixue.platform.service.MysqlLabService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/mysql-lab")
public class MysqlLabController {
    private final MysqlLabService labService;

    public MysqlLabController(MysqlLabService labService) {
        this.labService = labService;
    }

    @GetMapping("/status")
    public Map<String,Object> status() {
        return Map.of("available", labService.available(), "service", "isolated-mysql-lab");
    }

    @GetMapping("/current")
    public EnvironmentView current(@AuthenticationPrincipal UserPrincipal user) {
        return labService.current(user);
    }

    @PostMapping
    public EnvironmentView create(@RequestBody(required=false) CreateRequest request,
                                  @AuthenticationPrincipal UserPrincipal user) {
        return labService.create(request, user);
    }

    @PostMapping("/{id}/execute")
    public ExecuteResponse execute(@PathVariable Long id, @Valid @RequestBody ExecuteRequest request,
                                   @AuthenticationPrincipal UserPrincipal user) {
        return labService.execute(id, request, user);
    }

    @PostMapping("/{id}/reset")
    public EnvironmentView reset(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal user) {
        return labService.reset(id, user);
    }

    @DeleteMapping("/{id}")
    public void close(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal user) {
        labService.delete(id, user);
    }
}