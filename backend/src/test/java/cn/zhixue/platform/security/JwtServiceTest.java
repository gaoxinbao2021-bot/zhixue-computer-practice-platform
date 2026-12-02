package cn.zhixue.platform.security;

import cn.zhixue.platform.entity.User;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {
    private static final String SECRET = "01234567890123456789012345678901";

    @Test
    void generatedTokenCanBeParsed() {
        User user = new User();
        user.setId(7L);
        user.setUsername("student001");
        user.setPasswordHash("not-used");
        user.setDisplayName("测试学生");
        user.setRole("STUDENT");
        user.setEnabled(true);

        JwtService service = new JwtService(SECRET, 30);
        String token = service.generate(new UserPrincipal(user));

        assertNotNull(token);
        assertEquals("student001", service.subject(token));
        assertEquals(0, service.tokenVersion(token));

        user.setTokenVersion(9);
        String refreshed = service.generate(new UserPrincipal(user));
        assertEquals(9, service.tokenVersion(refreshed));
    }

    @Test
    void shortSecretIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("too-short", 30));
    }
}