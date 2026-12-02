package cn.zhixue.platform.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PasswordGeneratorTest {
    private final PasswordGenerator generator = new PasswordGenerator();

    @Test void generatedPasswordHasExpectedLengthAndCharacterVariety() {
        String password = generator.generate();
        assertEquals(16, password.length());
        assertTrue(password.chars().anyMatch(Character::isUpperCase));
        assertTrue(password.chars().anyMatch(Character::isLowerCase));
        assertTrue(password.chars().anyMatch(Character::isDigit));
    }

    @Test void generatesDifferentPasswordsAcrossCalls() {
        assertNotEquals(generator.generate(), generator.generate());
    }
}
