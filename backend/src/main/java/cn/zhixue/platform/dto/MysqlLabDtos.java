package cn.zhixue.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class MysqlLabDtos {
    private MysqlLabDtos(){}
    public record CreateRequest(String dataset){}
    public record EnvironmentView(Long id,String dataset,String status,LocalDateTime createdAt,LocalDateTime lastActiveAt){}
    public record ExecuteRequest(@NotBlank @Size(max=50000) String sql){}
    public record ExecuteResponse(String statementType,List<String> columns,List<Map<String,Object>> rows,
        Integer affectedRows,Long elapsedMs,Boolean truncated){}
}