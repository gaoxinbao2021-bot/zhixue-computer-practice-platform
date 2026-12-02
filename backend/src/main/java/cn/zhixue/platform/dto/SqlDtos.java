package cn.zhixue.platform.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;

public final class SqlDtos {
    private SqlDtos() {}

    public record SqlTestCaseInput(
            @Size(max = 30000) String setupSql,
            @NotBlank @Size(max = 10000) String validationSql,
            @NotBlank @Size(max = 20000) String expectedResultJson,
            @NotNull @Min(1) @Max(1000) Integer weight,
            Boolean hidden) {}

    public record ReplaceSqlTestCasesRequest(
            @NotEmpty @Size(max = 20) List<@Valid SqlTestCaseInput> items) {}

    public record SqlTestCaseView(Long id, Integer sortNo, String setupSql,
            String validationSql, String expectedResultJson, Integer weight, Boolean hidden) {}

    public record SqlSubmissionRequest(
            @NotNull Long paperQuestionId,
            @NotBlank @Size(max = 50000) String sourceSql) {}

    public record SqlSubmissionView(Long submissionId, String status,
            Integer score, Integer maxScore, Integer passedCases, Integer totalCases,
            LocalDateTime createdAt, LocalDateTime updatedAt) {}
}
