package com.codelab.source;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Splits Java source code into {@link Token}s, the way the first stage of a compiler does.
 *
 * <p>Both halves of CodeLab are built on this class:
 * <ul>
 *   <li>the grader uses it to find the class with {@code main} and to spot blocked APIs, and</li>
 *   <li>the copy detector uses it to compare programs by their structure, ignoring
 *       spacing, comments and variable names.</li>
 * </ul>
 *
 * <p>The tokenizer never throws on bad input. Students submit unfinished code all the time;
 * the compiler reports those errors properly, so here we simply do our best.
 */
public final class JavaTokenizer {

    /** Java's reserved words. Contextual words such as {@code var} and {@code record} are left as identifiers. */
    private static final Set<String> KEYWORDS = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class",
            "const", "continue", "default", "do", "double", "else", "enum", "extends", "final",
            "finally", "float", "for", "goto", "if", "implements", "import", "instanceof", "int",
            "interface", "long", "native", "new", "package", "private", "protected", "public",
            "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this",
            "throw", "throws", "transient", "try", "void", "volatile", "while",
            "true", "false", "null");

    /** Multi-character symbols, longest first so that ">>>=" wins over ">>" and ">". */
    private static final List<String> LONG_SYMBOLS = List.of(
            ">>>=", "<<=", ">>=", ">>>", "...", "->", "::", "++", "--", "&&", "||", "==", "!=",
            "<=", ">=", "+=", "-=", "*=", "/=", "%=", "&=", "|=", "^=", "<<", ">>");

    private final String src;
    private final List<Token> tokens = new ArrayList<>();
    private int pos = 0;
    private int line = 1;

    private JavaTokenizer(String source) {
        this.src = UnicodeEscapes.translate(source);
    }

    /** Tokenizes a whole source file. */
    public static List<Token> tokenize(String source) {
        return new JavaTokenizer(source).run();
    }

    public static boolean isKeyword(String word) {
        return KEYWORDS.contains(word);
    }

    private List<Token> run() {
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == '\n') {
                line++;
                pos++;
            } else if (Character.isWhitespace(c)) {
                pos++;
            } else if (lookingAt("//")) {
                skipLineComment();
            } else if (lookingAt("/*")) {
                skipBlockComment();
            } else if (lookingAt("\"\"\"")) {
                readTextBlock();
            } else if (c == '"') {
                readQuoted('"', TokenType.STRING);
            } else if (c == '\'') {
                readQuoted('\'', TokenType.CHAR);
            } else if (Character.isDigit(c) || (c == '.' && Character.isDigit(peek(1)))) {
                readNumber();
            } else if (Character.isJavaIdentifierStart(c)) {
                readWord();
            } else {
                readSymbol();
            }
        }
        return List.copyOf(tokens);
    }

    private boolean lookingAt(String text) {
        return src.startsWith(text, pos);
    }

    /** The character {@code offset} places ahead, or 0 past the end of the input. */
    private char peek(int offset) {
        int index = pos + offset;
        return index < src.length() ? src.charAt(index) : '\0';
    }

    private void add(TokenType type, int start, int startLine) {
        tokens.add(new Token(type, src.substring(start, pos), startLine));
    }

    private void skipLineComment() {
        while (pos < src.length() && src.charAt(pos) != '\n') {
            pos++;
        }
    }

    private void skipBlockComment() {
        pos += 2;
        while (pos < src.length() && !lookingAt("*/")) {
            if (src.charAt(pos) == '\n') {
                line++;
            }
            pos++;
        }
        pos = Math.min(src.length(), pos + 2);
    }

    private void readTextBlock() {
        int start = pos;
        int startLine = line;
        pos += 3;
        while (pos < src.length() && !lookingAt("\"\"\"")) {
            char c = src.charAt(pos);
            if (c == '\\') {
                if (peek(1) == '\n') {
                    line++;
                }
                pos += 2;
                continue;
            }
            if (c == '\n') {
                line++;
            }
            pos++;
        }
        pos = Math.min(src.length(), pos + 3);
        add(TokenType.STRING, start, startLine);
    }

    /** Reads "..." or '...'. An unclosed literal stops at the end of the line, like javac. */
    private void readQuoted(char quote, TokenType type) {
        int start = pos;
        pos++;
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == '\\') {
                pos = Math.min(src.length(), pos + 2);
            } else if (c == quote) {
                pos++;
                break;
            } else if (c == '\n') {
                break;
            } else {
                pos++;
            }
        }
        add(type, start, line);
    }

    private void readNumber() {
        int start = pos;
        boolean hex = lookingAt("0x") || lookingAt("0X");
        while (pos < src.length()) {
            char c = src.charAt(pos);
            char previous = pos > start ? src.charAt(pos - 1) : '\0';
            // The sign in 1e-5 (or 0x1p-3 for hex) belongs to the number; in 1-5 it does not.
            boolean exponentSign = (c == '+' || c == '-')
                    && (hex ? (previous == 'p' || previous == 'P') : (previous == 'e' || previous == 'E'));
            if (Character.isLetterOrDigit(c) || c == '_' || c == '.' || exponentSign) {
                pos++;
            } else {
                break;
            }
        }
        add(TokenType.NUMBER, start, line);
    }

    private void readWord() {
        int start = pos;
        while (pos < src.length() && Character.isJavaIdentifierPart(src.charAt(pos))) {
            pos++;
        }
        String word = src.substring(start, pos);
        tokens.add(new Token(KEYWORDS.contains(word) ? TokenType.KEYWORD : TokenType.IDENTIFIER, word, line));
    }

    private void readSymbol() {
        int start = pos;
        for (String symbol : LONG_SYMBOLS) {
            if (lookingAt(symbol)) {
                pos += symbol.length();
                add(TokenType.SYMBOL, start, line);
                return;
            }
        }
        pos++;
        add(TokenType.SYMBOL, start, line);
    }
}
