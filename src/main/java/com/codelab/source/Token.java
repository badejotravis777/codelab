package com.codelab.source;

/**
 * One "word" of a Java program, with the line it appeared on.
 *
 * <p>For {@code int total = 0;} the tokenizer produces five tokens:
 * {@code int} (KEYWORD), {@code total} (IDENTIFIER), {@code =} (SYMBOL),
 * {@code 0} (NUMBER) and {@code ;} (SYMBOL). Spaces and comments are dropped.
 *
 * @param type what kind of token this is
 * @param text the exact characters from the source code
 * @param line the line number, starting at 1
 */
public record Token(TokenType type, String text, int line) {

    /** True when this token is exactly the given text, e.g. {@code token.is("class")}. */
    public boolean is(String expected) {
        return text.equals(expected);
    }

    public boolean isIdentifier() {
        return type == TokenType.IDENTIFIER;
    }
}
