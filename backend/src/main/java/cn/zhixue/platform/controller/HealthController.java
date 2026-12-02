package cn.zhixue.platform.controller;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController public class HealthController {
 @GetMapping("/api/health") public Map<String,String> health(){return Map.of("service","zhixue-platform","status","UP","springBoot","3.5.16");}
}