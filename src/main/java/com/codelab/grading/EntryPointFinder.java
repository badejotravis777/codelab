package com.codelab.grading;

import com.codelab.source.Token;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/**
 * Works out which class to run, so students can name their class anything they like.
 *
 * <p>Java has two rules we must follow: a {@code public} class must live in a file with the same
 * name, and the {@code java} command needs the name of the class that has {@code main}. This class
 * walks through the tokens, keeping track of which class body it is inside (using a stack, because
 * classes can be nested), and notes the top-level class whose body declares {@code main}.
 */
public final class EntryPointFinder {

    /** Thrown when the code has no class or no main method; the message is shown to the student. */
    public static final class NoEntryPointException extends Exception {
        public NoEntryPointException(String message) {
            super(message);
        }
    }

    private static final Set<String> TYPE_KEYWORDS = Set.of("class", "interface", "enum", "record");
    private static final Set<String> MODIFIERS = Set.of(
            "public", "protected", "private", "static", "final", "abstract", "sealed", "non-sealed", "strictfp");

    /** A class body we are currently inside: its name and the brace depth its body opened at. */
    private record Scope(String name, int depth) {
    }

    private EntryPointFinder() {
    }

    public static EntryPoint find(List<Token> tokens) throws NoEntryPointException {
        String packageName = "";
        String firstTopLevel = null;
        String publicTopLevel = null;
        String mainOwner = null;
        String pendingType = null;
        Deque<Scope> scopes = new ArrayDeque<>();
        int depth = 0;

        for (int i = 0; i < tokens.size(); i++) {
            Token token = tokens.get(i);

            if (depth == 0 && token.is("package")) {
                StringBuilder name = new StringBuilder();
                int j = i + 1;
                while (j < tokens.size() && !tokens.get(j).is(";")) {
                    name.append(tokens.get(j).text());
                    j++;
                }
                packageName = name.toString();
                i = j;
                continue;
            }

            if (isTypeDeclaration(tokens, i)) {
                String name = tokens.get(i + 1).text();
                pendingType = name;
                if (depth == 0) {
                    if (firstTopLevel == null) {
                        firstTopLevel = name;
                    }
                    if (publicTopLevel == null && hasModifier(tokens, i, "public")) {
                        publicTopLevel = name;
                    }
                }
            } else if (token.is("{")) {
                depth++;
                if (pendingType != null) {
                    scopes.push(new Scope(pendingType, depth));
                    pendingType = null;
                }
            } else if (token.is("}")) {
                if (!scopes.isEmpty() && scopes.peek().depth() == depth) {
                    scopes.pop();
                }
                depth = Math.max(0, depth - 1);
            } else if (isMainMethod(tokens, i) && scopes.size() == 1 && scopes.peek().depth() == depth
                    && mainOwner == null) {
                mainOwner = scopes.peek().name();
            }
        }

        if (firstTopLevel == null) {
            throw new NoEntryPointException("No class found. Your code needs a class, for example:\n"
                    + "public class Main {\n    public static void main(String[] args) {\n        ...\n    }\n}");
        }
        if (mainOwner == null) {
            throw new NoEntryPointException("No main method found. Add this inside your class:\n"
                    + "public static void main(String[] args) { ... }");
        }
        String fileClass = publicTopLevel != null ? publicTopLevel : mainOwner;
        return new EntryPoint(packageName, fileClass, mainOwner);
    }

    /** {@code class Name}, {@code record Name(...)} etc. — but not {@code Main.class}. */
    private static boolean isTypeDeclaration(List<Token> tokens, int i) {
        Token token = tokens.get(i);
        if (!TYPE_KEYWORDS.contains(token.text()) || i + 1 >= tokens.size() || !tokens.get(i + 1).isIdentifier()) {
            return false;
        }
        if (i > 0 && tokens.get(i - 1).is(".")) {
            return false; // Main.class is a class literal, not a declaration.
        }
        if (token.is("record")) {
            // "record" is only a keyword in "record Name(" or "record Name<"; otherwise it is a variable name.
            return i + 2 < tokens.size() && (tokens.get(i + 2).is("(") || tokens.get(i + 2).is("<"));
        }
        return true;
    }

    /** Looks backwards over modifiers such as {@code public final} before a declaration. */
    private static boolean hasModifier(List<Token> tokens, int declaration, String modifier) {
        for (int j = declaration - 1; j >= 0; j--) {
            Token token = tokens.get(j);
            if (token.is(modifier)) {
                return true;
            }
            if (!MODIFIERS.contains(token.text())) {
                return false;
            }
        }
        return false;
    }

    /** {@code static void main(} — the classic entry point. */
    private static boolean isMainMethod(List<Token> tokens, int i) {
        if (!tokens.get(i).is("main") || i + 1 >= tokens.size() || !tokens.get(i + 1).is("(")) {
            return false;
        }
        if (i == 0 || !tokens.get(i - 1).is("void")) {
            return false;
        }
        for (int j = i - 2; j >= 0 && MODIFIERS.contains(tokens.get(j).text()); j--) {
            if (tokens.get(j).is("static")) {
                return true;
            }
        }
        return false;
    }
}
