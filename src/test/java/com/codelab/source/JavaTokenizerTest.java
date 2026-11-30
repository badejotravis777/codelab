package com.codelab.source;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JavaTokenizerTest {

    private static List<String> texts(String source) {
        return JavaTokenizer.tokenize(source).stream().map(Token::text).toList();
    }

    @Test
    void splitsASimpleStatementIntoTokens() {
        List<Token> tokens = JavaTokenizer.tokenize("int total = 0;");

        assertThat(tokens).extracting(Token::text).containsExactly("int", "total", "=", "0", ";");
        assertThat(tokens).extracting(Token::type).containsExactly(
                TokenType.KEYWORD, TokenType.IDENTIFIER, TokenType.SYMBOL, TokenType.NUMBER, TokenType.SYMBOL);
    }

    @Test
    void dropsCommentsAndKeepsLineNumbers() {
        List<Token> tokens = JavaTokenizer.tokenize("""
                // a comment
                int a; /* a block
                comment */ int b;
                """);

        assertThat(tokens).extracting(Token::text).containsExactly("int", "a", ";", "int", "b", ";");
        assertThat(tokens.get(0).line()).isEqualTo(2);
        assertThat(tokens.get(3).line()).isEqualTo(3);
    }

    @Test
    void keepsStringsAndCharsAsSingleTokens() {
        assertThat(texts("print(\"a // not a comment\", 'x', '\\'');"))
                .containsExactly("print", "(", "\"a // not a comment\"", ",", "'x'", ",", "'\\''", ")", ";");
    }

    @Test
    void readsTextBlocks() {
        List<Token> tokens = JavaTokenizer.tokenize("String s = \"\"\"\n  hi\n  \"\"\"; int x;");

        assertThat(tokens.get(3).type()).isEqualTo(TokenType.STRING);
        assertThat(tokens.get(5).line()).isEqualTo(3);
    }

    @Test
    void readsNumbersIncludingExponentsAndSuffixes() {
        assertThat(texts("x = 1e-5 + 0x1F - 1_000L - .5f;"))
                .containsExactly("x", "=", "1e-5", "+", "0x1F", "-", "1_000L", "-", ".5f", ";");
    }

    @Test
    void prefersLongestSymbols() {
        assertThat(texts("a >>>= b; c -> d; e::f; g != h"))
                .contains(">>>=", "->", "::", "!=");
    }

    @Test
    void translatesUnicodeEscapesLikeTheCompiler() {
        // Runtime is how someone might try to hide the word "Runtime".
        assertThat(texts("\\u0052untime r;")).containsExactly("Runtime", "r", ";");
        // An escaped backslash is not the start of an escape.
        assertThat(UnicodeEscapes.translate("\"\\\\u0041\"")).isEqualTo("\"\\\\u0041\"");
    }

    @Test
    void neverThrowsOnUnfinishedCode() {
        assertThat(texts("String s = \"unclosed\nint x = /* never closed")).isNotEmpty();
    }
}
