package com.codelab.source;

/**
 * The kinds of "words" a Java program is made of.
 *
 * <p>An {@code enum} is a type with a fixed list of possible values. A variable of type
 * {@code TokenType} can only ever be one of these five, which the compiler checks for us.
 */
public enum TokenType {
    /** Names chosen by the programmer: {@code total}, {@code Scanner}, {@code main}. */
    IDENTIFIER,
    /** Reserved words: {@code class}, {@code int}, {@code for}, {@code true}. */
    KEYWORD,
    /** Number literals: {@code 42}, {@code 3.14}, {@code 0xFF}, {@code 1_000L}. */
    NUMBER,
    /** Text literals: {@code "hello"} and text blocks. */
    STRING,
    /** Character literals: {@code 'a'}, {@code '\n'}. */
    CHAR,
    /** Symbols: {@code +}, {@code ==}, {@code (}, {@code ;}, {@code ->}. */
    SYMBOL
}
