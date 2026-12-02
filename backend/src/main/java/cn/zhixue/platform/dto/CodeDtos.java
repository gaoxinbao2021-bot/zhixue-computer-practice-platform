package cn.zhixue.platform.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.List;

public final class CodeDtos {
    private CodeDtos(){}
    public record RunRequest(@NotBlank String language,
        @NotBlank @Size(max=80000) String sourceCode,
        @Size(max=20000) String stdin){}
    public record RunResponse(Long submissionId,String token,String status,String language){}
    public record LanguageView(String key,String languageId){}
    public record ResultView(Long submissionId,String status,String language,String stdout,String stderr,
        String compileOutput,String message,Double time,Integer memory,LocalDateTime createdAt){}
}