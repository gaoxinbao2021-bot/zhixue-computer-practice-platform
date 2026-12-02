package cn.zhixue.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.sql-evaluation")
public class SqlEvaluationProperties {
    private int pollDelayMs = 1500;
    private int initialDelayMs = 5000;
    private int maxCases = 20;
    private int maxStatements = 80;
    private int maxSourceChars = 50000;
    private int maxCaseExecutionSeconds = 15;

    public int getPollDelayMs() { return pollDelayMs; }
    public void setPollDelayMs(int value) { pollDelayMs = value; }
    public int getInitialDelayMs() { return initialDelayMs; }
    public void setInitialDelayMs(int value) { initialDelayMs = value; }
    public int getMaxCases() { return maxCases; }
    public void setMaxCases(int value) { maxCases = value; }
    public int getMaxStatements() { return maxStatements; }
    public void setMaxStatements(int value) { maxStatements = value; }
    public int getMaxSourceChars() { return maxSourceChars; }
    public void setMaxSourceChars(int value) { maxSourceChars = value; }
    public int getMaxCaseExecutionSeconds() { return maxCaseExecutionSeconds; }
    public void setMaxCaseExecutionSeconds(int value) { maxCaseExecutionSeconds = value; }
}
