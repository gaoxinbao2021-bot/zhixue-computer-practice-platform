package cn.zhixue.platform.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;

public final class ProgramDtos {
    private ProgramDtos() {}

    public record ProgramTestCaseInput(
            @Size(max = 20000) String inputText,
            @NotNull @Size(max = 20000) String expectedOutput,
            @NotNull @Min(1) @Max(1000) Integer weight,
            Boolean hidden) {}

    public record ReplaceProgramTestCasesRequest(
            @NotEmpty @Size(max = 50) List<@Valid ProgramTestCaseInput> items) {}

    public record ProgramTestCaseView(
            Long id, Integer sortNo, String inputText, String expectedOutput,
            Integer weight, Boolean hidden) {}

    public record ProgramSubmissionRequest(
            @NotNull Long paperQuestionId,
            @NotBlank @Size(max = 16) String language,
            @NotBlank @Size(max = 80000) String sourceCode) {}

    public record ProgramSubmissionView(
            Long submissionId, String status, String language,
            Integer score, Integer maxScore, Integer passedCases, Integer totalCases,
            LocalDateTime createdAt, LocalDateTime updatedAt) {}
}
