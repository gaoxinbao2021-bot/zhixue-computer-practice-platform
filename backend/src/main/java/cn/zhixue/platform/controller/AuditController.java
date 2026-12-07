package cn.zhixue.platform.controller;

import cn.zhixue.platform.entity.AuditLog;
import cn.zhixue.platform.mapper.AuditLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/audit-logs")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {
    private final AuditLogMapper mapper;
    public AuditController(AuditLogMapper mapper) { this.mapper = mapper; }

    @GetMapping
    public List<AuditLog> list(@RequestParam(defaultValue="100") int limit,
            @RequestParam(required=false) String module,
            @RequestParam(required=false) String action,
            @RequestParam(required=false) Long actorUserId,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        return mapper.selectList(new LambdaQueryWrapper<AuditLog>()
                .eq(module != null && !module.isBlank(), AuditLog::getModule, module)
                .eq(action != null && !action.isBlank(), AuditLog::getAction, action)
                .eq(actorUserId != null, AuditLog::getActorUserId, actorUserId)
                .ge(from != null, AuditLog::getCreatedAt, from)
                .le(to != null, AuditLog::getCreatedAt, to)
                .orderByDesc(AuditLog::getId)
                .last("LIMIT " + safeLimit));
    }
}
