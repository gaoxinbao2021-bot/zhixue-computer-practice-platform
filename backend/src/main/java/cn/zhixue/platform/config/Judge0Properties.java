package cn.zhixue.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
@ConfigurationProperties(prefix = "app.judge0")
public class Judge0Properties {
    private String baseUrl = "";
    private String authToken = "";
    private Map<String,String> languageIds = new LinkedHashMap<>();
    private double cpuTimeLimit = 2.0;
    private double wallTimeLimit = 5.0;
    private int memoryLimitKb = 131072;
    private int maxSourceChars = 80000;

    public String getBaseUrl(){return baseUrl;}
    public void setBaseUrl(String v){baseUrl=v;}
    public String getAuthToken(){return authToken;}
    public void setAuthToken(String v){authToken=v;}
    public Map<String,String> getLanguageIds(){return languageIds;}
    public void setLanguageIds(Map<String,String> v){languageIds=v==null?new LinkedHashMap<>():v;}
    public double getCpuTimeLimit(){return cpuTimeLimit;}
    public void setCpuTimeLimit(double v){cpuTimeLimit=v;}
    public double getWallTimeLimit(){return wallTimeLimit;}
    public void setWallTimeLimit(double v){wallTimeLimit=v;}
    public int getMemoryLimitKb(){return memoryLimitKb;}
    public void setMemoryLimitKb(int v){memoryLimitKb=v;}
    public int getMaxSourceChars(){return maxSourceChars;}
    public void setMaxSourceChars(int v){maxSourceChars=v;}
}