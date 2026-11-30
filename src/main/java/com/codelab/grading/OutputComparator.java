package com.codelab.grading;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Decides whether a program printed the right thing, and if not, explains the first difference
 * in plain English. Good feedback is the whole point of auto-grading: "Line 3: expected 15 but
 * your program printed 16" teaches far more than "Wrong answer".
 */
public final class OutputComparator {

    /** The result of a comparison: did it match, and if not, a hint for the student. */
    public record Comparison(boolean matches, String hint) {

        static Comparison match() {
            return new Comparison(true, "");
        }

        static Comparison mismatch(String hint) {
            return new Comparison(false, hint);
        }
    }

    private OutputComparator() {
    }

    public static Comparison compare(String expected, String actual, ComparisonMode mode) {
        return switch (mode) {
            case EXACT -> compareLines(lines(expected, false), lines(actual, false));
            case IGNORE_TRAILING_SPACES -> compareLines(lines(expected, true), lines(actual, true));
            case IGNORE_ALL_SPACING -> compareWords(expected, actual);
        };
    }

    /** Splits text into lines. When {@code lenient}, trailing spaces and trailing blank lines are dropped. */
    static List<String> lines(String text, boolean lenient) {
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        List<String> lines = new ArrayList<>(Arrays.asList(normalized.split("\n", -1)));
        if (lenient) {
            lines.replaceAll(String::stripTrailing);
            while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
                lines.remove(lines.size() - 1);
            }
        } else if (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
            // "a\nb\n" splits into [a, b, ""]: that final "" just means the text ended with a newline.
            lines.remove(lines.size() - 1);
        }
        return lines;
    }

    private static Comparison compareLines(List<String> expected, List<String> actual) {
        int shared = Math.min(expected.size(), actual.size());
        for (int i = 0; i < shared; i++) {
            if (!expected.get(i).equals(actual.get(i))) {
                return Comparison.mismatch("Line " + (i + 1) + ": expected " + quote(expected.get(i))
                        + " but your program printed " + quote(actual.get(i)) + describeSpacing(expected.get(i), actual.get(i)));
            }
        }
        if (actual.size() < expected.size()) {
            return Comparison.mismatch("Your program printed " + plural(actual.size(), "line")
                    + "; the expected output has " + plural(expected.size(), "line")
                    + ". The first missing line is " + quote(expected.get(actual.size())) + ".");
        }
        if (actual.size() > expected.size()) {
            return Comparison.mismatch("Your program printed " + plural(actual.size(), "line")
                    + "; the expected output has only " + plural(expected.size(), "line")
                    + ". The first extra line is " + quote(actual.get(expected.size())) + ".");
        }
        return Comparison.match();
    }

    private static Comparison compareWords(String expected, String actual) {
        String[] want = words(expected);
        String[] got = words(actual);
        int shared = Math.min(want.length, got.length);
        for (int i = 0; i < shared; i++) {
            if (!want[i].equals(got[i])) {
                return Comparison.mismatch("Word " + (i + 1) + ": expected " + quote(want[i])
                        + " but your program printed " + quote(got[i]) + ".");
            }
        }
        if (want.length != got.length) {
            return Comparison.mismatch("Your program printed " + plural(got.length, "word")
                    + "; the expected output has " + plural(want.length, "word") + ".");
        }
        return Comparison.match();
    }

    private static String[] words(String text) {
        String trimmed = text.strip();
        return trimmed.isEmpty() ? new String[0] : trimmed.split("\\s+");
    }

    /** Points out differences students cannot see, such as a missing space. */
    private static String describeSpacing(String expected, String actual) {
        if (expected.replace(" ", "").equals(actual.replace(" ", ""))) {
            return " (the only difference is spacing).";
        }
        if (expected.equalsIgnoreCase(actual)) {
            return " (the only difference is upper/lower case).";
        }
        return ".";
    }

    private static String quote(String text) {
        String shown = text.length() > 120 ? text.substring(0, 117) + "..." : text;
        return "\"" + shown + "\"";
    }

    private static String plural(int count, String noun) {
        return count + " " + noun + (count == 1 ? "" : "s");
    }
}
