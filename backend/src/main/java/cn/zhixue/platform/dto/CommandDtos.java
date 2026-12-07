package cn.zhixue.platform.dto;
import jakarta.validation.Valid;import jakarta.validation.constraints.*;import java.time.LocalDateTime;import java.util.List;
public final class CommandDtos {private CommandDtos(){}
 public record CommandTestCaseInput(@NotBlank @Pattern(regexp="(?i)BASH|POWERSHELL|WINDOWS_POWERSHELL") String shell,@Size(max=30000) String setupScript,@NotBlank @Size(max=30000) String validationScript,@NotNull @Size(max=8000) String expectedOutput,@NotNull @Min(0) @Max(255) Integer expectedExitCode,@NotNull @Min(1) @Max(1000) Integer weight,Boolean hidden,@NotNull @Min(1) @Max(15) Integer timeoutSeconds){}
 public record ReplaceCommandTestCasesRequest(@NotEmpty @Size(max=12) List<@Valid CommandTestCaseInput> items){}
 public record CommandTestCaseView(Long id,Integer sortNo,String shell,String setupScript,String validationScript,String expectedOutput,Integer expectedExitCode,Integer weight,Boolean hidden,Integer timeoutSeconds){}
 public record CommandSubmissionRequest(@NotNull Long paperQuestionId,@NotBlank @Size(max=20000) String sourceCommand){}
 public record CommandSubmissionView(Long submissionId,String status,Integer score,Integer maxScore,Integer passedCases,Integer totalCases,LocalDateTime createdAt,LocalDateTime updatedAt){}
}