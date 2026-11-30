package com.codelab.service;

import java.security.SecureRandom;

/** Password rules and random codes. {@link SecureRandom} is used because ordinary Random is guessable. */
public final class Passwords {

    public static final int MIN_LENGTH = 8;
    /** BCrypt only looks at the first 72 bytes of a password. */
    public static final int MAX_LENGTH = 72;

    /** No 0/O or 1/l/I, which are easy to mix up when read aloud or copied from a board. */
    private static final String READABLE = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static final String CODE_CHARS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private Passwords() {
    }

    public static String randomPassword() {
        return random(READABLE, 12);
    }

    /** A short code such as {@code K7QX2M} that students type to join a course. */
    public static String randomJoinCode() {
        return random(CODE_CHARS, 6);
    }

    private static String random(String alphabet, int length) {
        StringBuilder out = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            out.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
        }
        return out.toString();
    }

    /** Throws if a new password breaks the rules; the message explains which one. */
    public static void check(String password, String username) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw new CodeLabException("Passwords need at least " + MIN_LENGTH + " characters.");
        }
        if (password.length() > MAX_LENGTH) {
            throw new CodeLabException("Passwords can have at most " + MAX_LENGTH + " characters.");
        }
        if (password.equalsIgnoreCase(username)) {
            throw new CodeLabException("Your password cannot be the same as your username.");
        }
    }
}
