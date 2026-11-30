package com.codelab.grading;

/**
 * How strictly a program's output must match the expected output.
 *
 * <p>Each constant carries a human-readable label (used in the lecturer's form). Enum
 * constants can have fields and constructors just like classes.
 */
public enum ComparisonMode {

    /** Character for character, except that Windows (\r\n) and Unix (\n) line endings are treated alike. */
    EXACT("Exact match"),

    /** Ignores spaces at the end of lines and blank lines at the very end. The friendliest default. */
    IGNORE_TRAILING_SPACES("Ignore trailing spaces (recommended)"),

    /** Compares the words/numbers only; any amount of spacing or line breaks between them is fine. */
    IGNORE_ALL_SPACING("Ignore all spacing");

    private final String label;

    ComparisonMode(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
