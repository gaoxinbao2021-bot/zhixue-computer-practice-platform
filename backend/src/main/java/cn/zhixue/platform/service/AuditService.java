package cn.zhixue.platform.service;

import cn.zhixue.platform.entity.AuditLog;
import cn.zhixue.platform.mapper.AuditLogMapper;
import cn.zhixue.platform.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.time.LocalDateTime;

@Service
public class AuditService {
    private final AuditLogMapper mapper;
    @Value("${app.audit.trust-forwarded-for:false}")
    private boolean trustForwardedFor;
    public AuditService(AuditLogMapper mapper) { this.mapper = mapper; }

    public void record(UserPrincipal actor, String action, String module, String targetType, Long targetId, String detail) {
        AuditLog row = new AuditLog();
        if (actor != null) {
            row.setActorUserId(actor.getId());
            row.setActorUsername(actor.getUsername());
        }
        row.setAction(action);
        row.setModule(module);
        row.setTargetType(targetType);
        row.setTargetId(targetId);
        row.setDetail(detail == null ? null : detail.substring(0, Math.min(detail.length(), 1000)));
        row.setCreatedAt(LocalDateTime.now());
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                String forwarded = trustForwardedFor ? request.getHeader("X-Forwarded-For") : null;
                row.setIpAddress(forwarded == null || forwarded.isBlank()
                    ? request.getRemoteAddr() : forwarded.split(",")[0].trim());
                String agent = request.getHeader("User-Agent");
                row.setUserAgent(agent == null ? null : agent.substring(0, Math.min(agent.length(), 255)));
            }
        } catch (Exception ignored) {
            // Auditing must not make the business action fail because request metadata is unavailable.
        }
        mapper.insert(row);
    }
}
