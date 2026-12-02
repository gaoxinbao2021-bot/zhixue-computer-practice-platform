package cn.zhixue.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.mysql-lab")
public class MysqlLabProperties {
    private String adminUrl;
    private String adminUsername;
    private String adminPassword;
    private String credentialSecret;
    private int maxQuerySeconds = 5;
    private int maxRows = 200;
    private int maxCellChars = 4096;

    public String getAdminUrl(){return adminUrl;}
    public void setAdminUrl(String v){adminUrl=v;}
    public String getAdminUsername(){return adminUsername;}
    public void setAdminUsername(String v){adminUsername=v;}
    public String getAdminPassword(){return adminPassword;}
    public void setAdminPassword(String v){adminPassword=v;}
    public String getCredentialSecret(){return credentialSecret;}
    public void setCredentialSecret(String v){credentialSecret=v;}
    public int getMaxQuerySeconds(){return maxQuerySeconds;}
    public void setMaxQuerySeconds(int v){maxQuerySeconds=v;}
    public int getMaxRows(){return maxRows;}
    public void setMaxRows(int v){maxRows=v;}
    public int getMaxCellChars(){return maxCellChars;}
    public void setMaxCellChars(int v){maxCellChars=v;}
}