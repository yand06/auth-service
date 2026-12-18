package com.laawe.purchasing.auth.util;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TempPasswordGeneratorTest {

    @Test
    void generatedPasswordsSatisfyPolicyAndEntropy() {
        Set<String> unique = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String password = TempPasswordGenerator.generate();

            assertTrue(password.matches("[A-Za-z0-9]{16}"));
            assertTrue(password.chars().anyMatch(Character::isLowerCase));
            assertTrue(password.chars().anyMatch(Character::isUpperCase));
            assertTrue(password.chars().anyMatch(Character::isDigit));
            assertFalse(password.matches(".*[0O1lI].*"));
            assertTrue(PasswordPolicy.isValid(password));

            unique.add(password);
        }
        assertTrue(unique.size() >= 500);
    }
}
