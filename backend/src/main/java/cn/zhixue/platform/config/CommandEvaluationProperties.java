package cn.zhixue.platform.config;
import org.springframework.boot.context.properties.ConfigurationProperties;
@ConfigurationProperties(prefix="app.command-runner")
public class CommandEvaluationProperties {
 private String baseUrl=""; private String token=""; private String windowsBaseUrl=""; private String windowsToken="";
 private int pollDelayMs=2000; private int initialDelayMs=5000; private int maxCases=12; private int maxSourceChars=20000; private int maxTimeoutSeconds=15;
 public String getBaseUrl(){return baseUrl;} public void setBaseUrl(String v){baseUrl=v;}
 public String getToken(){return token;} public void setToken(String v){token=v;}
 public String getWindowsBaseUrl(){return windowsBaseUrl;} public void setWindowsBaseUrl(String v){windowsBaseUrl=v;}
 public String getWindowsToken(){return windowsToken;} public void setWindowsToken(String v){windowsToken=v;}
 public int getPollDelayMs(){return pollDelayMs;} public void setPollDelayMs(int v){pollDelayMs=v;}
 public int getInitialDelayMs(){return initialDelayMs;} public void setInitialDelayMs(int v){initialDelayMs=v;}
 public int getMaxCases(){return maxCases;} public void setMaxCases(int v){maxCases=v;}
 public int getMaxSourceChars(){return maxSourceChars;} public void setMaxSourceChars(int v){maxSourceChars=v;}
 public int getMaxTimeoutSeconds(){return maxTimeoutSeconds;} public void setMaxTimeoutSeconds(int v){maxTimeoutSeconds=v;}
}