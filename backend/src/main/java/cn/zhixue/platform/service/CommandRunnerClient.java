package cn.zhixue.platform.service;
import cn.zhixue.platform.config.CommandEvaluationProperties;
import cn.zhixue.platform.entity.ExamCommandTestCase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
@Component public class CommandRunnerClient {
 private final CommandEvaluationProperties p; private final ObjectMapper json; private final HttpClient client;
 public CommandRunnerClient(CommandEvaluationProperties p,ObjectMapper j){this.p=p;this.json=j;this.client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();}
 public boolean available(ExamCommandTestCase t){RunnerEndpoint e=endpoint(t.getShell());return e!=null&&!e.baseUrl().isBlank()&&!e.token().isBlank();}
 private RunnerEndpoint endpoint(String shell){String key=shell==null?"":shell.trim().toUpperCase(Locale.ROOT);
  if("WINDOWS_POWERSHELL".equals(key))return new RunnerEndpoint(p.getWindowsBaseUrl(),p.getWindowsToken());
  if("BASH".equals(key)||"POWERSHELL".equals(key))return new RunnerEndpoint(p.getBaseUrl(),p.getToken());return null;}
 public EvaluationResult evaluate(ExamCommandTestCase t,String source){RunnerEndpoint e=endpoint(t.getShell());if(e==null||e.baseUrl().isBlank()||e.token().isBlank())throw new IllegalStateException("该命令环境对应的独立运行节点未配置");
  try{Map<String,Object>b=new LinkedHashMap<>();b.put("shell",t.getShell());b.put("setupScript",t.getSetupScript()==null?"":t.getSetupScript());b.put("commandScript",source);b.put("validationScript",t.getValidationScript());b.put("timeoutSeconds",t.getTimeoutSeconds());
   int seconds=t.getTimeoutSeconds()==null?5:t.getTimeoutSeconds();long startAllowance="WINDOWS_POWERSHELL".equalsIgnoreCase(t.getShell())?190L:10L;
   HttpRequest req=HttpRequest.newBuilder().uri(URI.create(e.baseUrl().replaceAll("/+$","")+"/evaluate")).timeout(Duration.ofSeconds(seconds*3L+startAllowance+10L))
    .header("Content-Type","application/json").header("X-Runner-Token",e.token()).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(b),StandardCharsets.UTF_8)).build();
   HttpResponse<String> resp=client.send(req,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));if(resp.statusCode()!=200)throw new IllegalStateException("运行节点 HTTP "+resp.statusCode());JsonNode n=json.readTree(resp.body());
   return new EvaluationResult(n.path("phase").asText(""),n.path("setupExitCode").asInt(-1),n.path("commandExitCode").asInt(-1),n.path("validationExitCode").asInt(-1),n.path("commandOutput").asText(""),n.path("commandStderr").asText(""),n.path("validationOutput").asText(""),n.path("validationStderr").asText(),n.path("timedOut").asBoolean(false),n.path("errorMessage").isMissingNode()||n.path("errorMessage").isNull()?null:n.path("errorMessage").asText(),n.path("elapsedMs").asLong(0));
  }catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException("命令评测被中断",ex);}catch(Exception ex){throw new IllegalStateException("无法连接独立命令运行节点："+ex.getMessage(),ex);}}
 private record RunnerEndpoint(String baseUrl,String token){}
 public record EvaluationResult(String phase,int setupExitCode,int commandExitCode,int validationExitCode,String commandOutput,String commandStderr,String validationOutput,String validationStderr,boolean timedOut,String errorMessage,long elapsedMs){}
}