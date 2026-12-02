package cn.zhixue.platform.service;

import org.springframework.stereotype.Component;
import java.security.SecureRandom;

@Component
public class PasswordGenerator {
    private static final char[] UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final char[] LOWER = "abcdefghijkmnopqrstuvwxyz".toCharArray();
    private static final char[] DIGITS = "23456789".toCharArray();
    private static final char[] SYMBOLS = "!@#$%".toCharArray();
    private static final String ALL = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%";
    private final SecureRandom random = new SecureRandom();

    public String generate() {
        char[] result = new char[16];
        result[0] = pick(UPPER);
        result[1] = pick(LOWER);
        result[2] = pick(DIGITS);
        result[3] = pick(SYMBOLS);
        for (int i = 4; i < result.length; i++) result[i] = ALL.charAt(random.nextInt(ALL.length()));
        for (int i = result.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            char tmp = result[i]; result[i] = result[j]; result[j] = tmp;
        }
        return new String(result);
    }

    private char pick(char[] source) {
        return source[random.nextInt(source.length)];
    }
}
