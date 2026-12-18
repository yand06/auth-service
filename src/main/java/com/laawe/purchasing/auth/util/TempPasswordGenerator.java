package com.laawe.purchasing.auth.util;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TempPasswordGenerator {

    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String ALL = UPPER + LOWER + DIGITS;
    private static final int LENGTH = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private TempPasswordGenerator() {
    }

    public static String generate() {
        List<Character> chars = new ArrayList<>(LENGTH);
        chars.add(randomFrom(UPPER));
        chars.add(randomFrom(LOWER));
        chars.add(randomFrom(DIGITS));
        while (chars.size() < LENGTH) {
            chars.add(randomFrom(ALL));
        }
        Collections.shuffle(chars, RANDOM);
        StringBuilder builder = new StringBuilder(LENGTH);
        chars.forEach(builder::append);
        return builder.toString();
    }

    private static char randomFrom(String pool) {
        return pool.charAt(RANDOM.nextInt(pool.length()));
    }
}
