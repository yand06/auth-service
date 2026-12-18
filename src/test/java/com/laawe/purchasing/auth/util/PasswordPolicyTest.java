package com.laawe.purchasing.auth.util;

import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordPolicyTest {

    @Test
    void rejectsWeakPasswords() {
        assertFalse(PasswordPolicy.isValid(null));
        assertFalse(PasswordPolicy.isValid("Abcdefgh123"));
        assertFalse(PasswordPolicy.isValid("abcdefghijkl"));
        assertFalse(PasswordPolicy.isValid("Abcdefghijkl"));
        assertFalse(PasswordPolicy.isValid("abcdefgh1234"));
        assertFalse(PasswordPolicy.isValid("            "));
    }

    @Test
    void acceptsValidPasswords() {
        assertTrue(PasswordPolicy.isValid("Abcdefgh1234"));
        assertTrue(PasswordPolicy.isValid("Str0ngPassword!"));
        assertTrue(PasswordPolicy.isValid("aA1aaaaaaaaa"));
        assertTrue(PasswordPolicy.isValid("abCDEFgh1234"));
    }

    @Test
    void validateThrowsWeakPasswordBusinessException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> PasswordPolicy.validate("weak"));
        assertEquals(ResponseCode.WEAK_PASSWORD, ex.getResponseCode());
    }

    @Test
    void validateAcceptsValidPassword() {
        assertDoesNotThrow(() -> PasswordPolicy.validate("Str0ngPassword!"));
    }
}
