package cn.zhixue.platform.service;

import cn.zhixue.platform.config.Judge0Properties;
import cn.zhixue.platform.dto.CodeDtos.*;
import cn.zhixue.platform.entity.CodeSubmission;
import cn.zhixue.platform.mapper.CodeSubmissionMapper;
import cn.zhixue.platform.security.UserPrincipal;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClientException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class Judge0ExecutionService {
    private final Judge0Properties properties;
    private final CodeSubmissionMapper submissions;
    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper objectMapper;

    public Judge0ExecutionService(Judge0Properties properties, CodeSubmissionMapper submissions,
                                  RestClient.Builder restClientBuilder, ObjectMapper objectMapper) {
        this.properties = properties;
        this.submissions = submissions;
        this.restClientBuilder = restClientBuilder;
        this.objectMapper = objectMapper;
    }

    public List<LanguageView> languages() {
        return properties.getLanguageIds().entrySet().stream()
            .filter(e -> e.getValue() != null && !e.getValue().isBlank())
            .sorted(Map.Entry.comparingByKey())
            .map(e -> new LanguageView(e.getKey(), e.getValue()))
            .toList();
    }

    public boolean isLanguageConfigured(String language) {
        if (language == null || language.isBlank()) return false;
        String id = properties.getLanguageIds().get(language.trim().toLowerCase(Locale.ROOT));
        return id != null && !id.isBlank();
    }

    public String submitEvaluationCase(String language, String sourceCode, String stdin) {
        String normalizedLanguage = language.trim().toLowerCase(Locale.ROOT);
        String configuredId = properties.getLanguageIds().get(normalizedLanguage);
        if (configuredId == null || configuredId.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该编程语言尚未配置");
        if (sourceCode == null || sourceCode.length() > properties.getMaxSourceChars())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "源代码超过允许长度");
        int languageId;
        try { languageId = Integer.parseInt(configuredId); }
        catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "语言 ID 配置无效");
        }
        Map<String,Object> body = new LinkedHashMap<>();
        body.put("language_id", languageId);
        body.put("source_code", sourceCode);
        body.put("stdin", stdin == null ? "" : stdin);
        body.put("cpu_time_limit", properties.getCpuTimeLimit());
        body.put("wall_time_limit", properties.getWallTimeLimit());
        body.put("memory_limit", properties.getMemoryLimitKb());
        body.put("enable_network", false);
        try {
            Map<String,Object> response = client().post()
                    .uri("/submissions?base64_encoded=false&wait=false")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            String token = response == null ? null : Objects.toString(response.get("token"), null);
            if (token == null || token.isBlank())
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "执行节点未返回任务令牌");
            return token;
        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "代码执行节点返回错误 (" + ex.getStatusCode().value() + ")");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "无法连接代码执行节点");
        }
    }

    public Map<String,Object> evaluationResult(String token) {
        try {
            Map<String,Object> result = client().get()
                    .uri("/submissions/{token}?base64_encoded=false", token)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (result == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "执行节点返回空结果");
            return result;
        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "读取执行结果失败 (" + ex.getStatusCode().value() + ")");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "无法连接代码执行节点");
        }
    }

    public RunResponse submit(RunRequest request, UserPrincipal user) {
        RestClient client = client();
        if (request.sourceCode().length() > properties.getMaxSourceChars()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "源代码超过允许长度");
        }
        String language = request.language().trim().toLowerCase(Locale.ROOT);
        String languageId = properties.getLanguageIds().get(language);
        if (languageId == null || languageId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该编程语言尚未在执行节点配置: " + language);
        }
        int id;
        try { id = Integer.parseInt(languageId); }
        catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "语言 ID 配置无效: " + language);
        }

        Map<String,Object> body = new LinkedHashMap<>();
        body.put("language_id", id);
        body.put("source_code", request.sourceCode());
        body.put("stdin", request.stdin() == null ? "" : request.stdin());
        body.put("cpu_time_limit", properties.getCpuTimeLimit());
        body.put("wall_time_limit", properties.getWallTimeLimit());
        body.put("memory_limit", properties.getMemoryLimitKb());
        body.put("enable_network", false);

        try {
            Map<String,Object> response = client.post()
                .uri("/submissions?base64_encoded=false&wait=false")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
            String token = response == null ? null : Objects.toString(response.get("token"), null);
            if (token == null || token.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "代码执行节点未返回任务令牌");
            }
            CodeSubmission row = new CodeSubmission();
            row.setUserId(user.getId());
            row.setLanguage(language);
            row.setSourceCode(request.sourceCode());
            row.setStdin(request.stdin());
            row.setJudgeToken(token);
            row.setStatus("QUEUED");
            row.setCreatedAt(LocalDateTime.now());
            row.setUpdatedAt(LocalDateTime.now());
            submissions.insert(row);
            return new RunResponse(row.getId(), token, row.getStatus(), language);
        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "代码执行节点返回错误 (" + ex.getStatusCode().value() + ")");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "无法连接代码执行节点");
        }
    }

    public ResultView result(Long submissionId, UserPrincipal user) {
        CodeSubmission row = submissions.selectById(submissionId);
        if (row == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "代码提交记录不存在");
        if (!Objects.equals(row.getUserId(), user.getId()) && !"ADMIN".equals(user.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权查看该代码提交记录");
        }
        try {
            Map<String,Object> result = client().get()
                .uri("/submissions/{token}?base64_encoded=false", row.getJudgeToken())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
            if (result == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "执行节点返回空结果");
            Object statusValue = result.get("status");
            String status = "PROCESSING";
            if (statusValue instanceof Map<?,?> statusMap && statusMap.get("description") != null) {
                status = Objects.toString(statusMap.get("description"));
            }
            row.setStatus(status);
            row.setResultJson(toJson(result));
            row.setUpdatedAt(LocalDateTime.now());
            submissions.updateById(row);
            return new ResultView(row.getId(), status, row.getLanguage(),
                stringValue(result.get("stdout")), stringValue(result.get("stderr")),
                stringValue(result.get("compile_output")), stringValue(result.get("message")),
                decimalValue(result.get("time")), integerValue(result.get("memory")), row.getCreatedAt());
        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "读取执行结果失败 (" + ex.getStatusCode().value() + ")");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "无法连接代码执行节点");
        }
    }

    public List<CodeSubmission> history(UserPrincipal user) {
        return submissions.selectList(new LambdaQueryWrapper<CodeSubmission>()
            .eq(CodeSubmission::getUserId, user.getId())
            .orderByDesc(CodeSubmission::getId)
            .last("LIMIT 100"));
    }

    private RestClient client() {
        String url = properties.getBaseUrl();
        if (url == null || url.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "在线编程执行节点尚未配置，请部署 Judge0 并设置 JUDGE0_BASE_URL");
        }
        RestClient.Builder builder = restClientBuilder.clone().baseUrl(url.replaceAll("/+$", ""));
        if (properties.getAuthToken() != null && !properties.getAuthToken().isBlank()) {
            builder.defaultHeader("X-Auth-Token", properties.getAuthToken());
        }
        return builder.build();
    }

    private String toJson(Map<String,Object> value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception ignored) { return "{}"; }
    }
    private String stringValue(Object value) { return value == null ? null : Objects.toString(value); }
    private Double decimalValue(Object value) {
        if (value == null) return null;
        try { return Double.valueOf(value.toString()); } catch (NumberFormatException ex) { return null; }
    }
    private Integer integerValue(Object value) {
        if (value == null) return null;
        try { return Integer.valueOf(value.toString()); } catch (NumberFormatException ex) { return null; }
    }
}