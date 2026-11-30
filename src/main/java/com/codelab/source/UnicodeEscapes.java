package com.codelab.source;

/**
 * Translates Unicode escapes such as {@code A} into the characters they stand for.
 *
 * <p>Why this matters: the Java compiler translates these escapes <em>before</em> it reads
 * anything else, even inside comments. That means {@code Runtime} really is the word
 * {@code Runtime}, and a comment containing {@code \u000a} really ends the line. Anyone trying
 * to sneak blocked code past our safety checks could use this trick, so we translate the
 * escapes exactly the way the compiler does (Java Language Specification, section 3.3)
 * before looking at the code.
 */
public final class UnicodeEscapes {

    private UnicodeEscapes() {
        // Utility class: only static methods, so nobody should create an instance.
    }

    public static String translate(String source) {
        if (source.indexOf("\\u") < 0) {
            return source; // Fast path: nothing to translate (true for almost every submission).
        }
        StringBuilder out = new StringBuilder(source.length());
        int backslashesInARow = 0;
        int i = 0;
        while (i < source.length()) {
            char c = source.charAt(i);
            if (c != '\\') {
                out.append(c);
                backslashesInARow = 0;
                i++;
                continue;
            }
            // A backslash starts an escape only if an even number of backslashes come before it.
            // So "\\u0041" (escaped backslash followed by u0041) is NOT an escape.
            boolean eligible = backslashesInARow % 2 == 0;
            int afterUs = i + 1;
            while (afterUs < source.length() && source.charAt(afterUs) == 'u') {
                afterUs++; // The JLS allows any number of u's: \\uuuu0041 is also valid.
            }
            if (eligible && afterUs > i + 1 && afterUs + 4 <= source.length()
                    && isHex(source, afterUs, afterUs + 4)) {
                out.append((char) Integer.parseInt(source.substring(afterUs, afterUs + 4), 16));
                backslashesInARow = 0;
                i = afterUs + 4;
            } else {
                out.append(c);
                backslashesInARow++;
                i++;
            }
        }
        return out.toString();
    }

    private static boolean isHex(String text, int from, int to) {
        for (int i = from; i < to; i++) {
            if (Character.digit(text.charAt(i), 16) < 0) {
                return false;
            }
        }
        return true;
    }
}
