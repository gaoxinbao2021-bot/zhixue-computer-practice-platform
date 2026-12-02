package cn.zhixue.platform.controller;
import cn.zhixue.platform.entity.AuditLog;
import cn.zhixue.platform.mapper.AuditLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/audit-logs")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {
    private final AuditLogMapper mapper;
    public AuditController(AuditLogMapper mapper) { this.mapper = mapper; }

    @GetMapping
    public List<AuditLog> list(@RequestParam(defaultValue="100") int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        return mapper.selectList(new LambdaQueryWrapper<AuditLog>()
            .orderByDesc(AuditLog::getId).last("LIMIT " + safeLimit));
    }
}
