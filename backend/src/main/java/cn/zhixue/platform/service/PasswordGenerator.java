package cn.zhixue.platform.service;

import org.springframework.stereotype.Component;
import java.security.SecureRandom;

@Component
public class PasswordGenerator {
    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%".toCharArray();
    private final SecureRandom random = new SecureRandom();

    public String generate() {
        StringBuilder value = new StringBuilder(16);
        for (int i = 0; i < 16; i++) value.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        return value.toString();
    }
}
