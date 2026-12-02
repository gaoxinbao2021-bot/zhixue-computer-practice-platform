package cn.zhixue.platform;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
@SpringBootApplication
@MapperScan("cn.zhixue.platform.mapper")
@ConfigurationPropertiesScan
@EnableMethodSecurity
public class ZhixueApplication {
    public static void main(String[] args) { SpringApplication.run(ZhixueApplication.class, args); }
}