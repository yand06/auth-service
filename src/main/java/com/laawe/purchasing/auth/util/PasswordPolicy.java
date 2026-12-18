package com.laawe.purchasing.auth.util;

import com.laawe.purchasing.common.constant.ResponseCode;
import com.laawe.purchasing.common.exception.BusinessException;
import com.laawe.purchasing.common.i18n.Translator;

public final class PasswordPolicy {

    private static final int MIN_LENGTH = 12;

    private PasswordPolicy() {
    }

    public static void validate(String password) {
        if (!isValid(password)) {
            throw new BusinessException(
                    ResponseCode.WEAK_PASSWORD,
                    Translator.toLocale(ResponseCode.WEAK_PASSWORD.getMessageKey())
            );
        }
    }

    public static boolean isValid(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            return false;
        }
        boolean hasUpper = false;
        boolean hasLower = false;
        boolean hasDigit = false;
        for (char c : password.toCharArray()) {
            if (Character.isUpperCase(c)) {
                hasUpper = true;
            } else if (Character.isLowerCase(c)) {
                hasLower = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            }
        }
        return hasUpper && hasLower && hasDigit;
    }
}
