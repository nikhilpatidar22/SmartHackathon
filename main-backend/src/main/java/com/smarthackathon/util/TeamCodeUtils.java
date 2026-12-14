package com.smarthackathon.util;

import java.security.SecureRandom;

/**
 * Generates the 8-character join codes stored in teams.team_code.
 *
 * The alphabet skips easily-confused characters (0/O, 1/I/L) so codes survive
 * being read aloud or photographed. 8 characters from 32 symbols give
 * ~1 trillion possibilities, well beyond guessing for a college hackathon.
 */
public final class TeamCodeUtils {

    private static final char[] ALPHABET =
            "ABCDEFGHJKMNPQRSTUVWXYZ23456789".toCharArray();
    private static final int CODE_LENGTH = 8;

    private static final SecureRandom RANDOM = new SecureRandom();

    private TeamCodeUtils() {
    }

    public static String generate() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
        }
        return code.toString();
    }

    /** Normalises user input before comparison with the stored code. */
    public static String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase(java.util.Locale.ROOT);
    }
}
