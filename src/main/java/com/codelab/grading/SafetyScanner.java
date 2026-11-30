package com.codelab.grading;

import com.codelab.source.Token;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Rejects code that tries to reach outside its little box: reading server files, opening network
 * connections, starting other programs, using reflection to break rules, and so on.
 *
 * <p><b>Important:</b> this is a first line of defence, not a complete sandbox. Since Java 18 there
 * is no built-in way to restrict what a running Java program may do (the old Security Manager is
 * gone), so real protection must come from the operating system: run student code in a container
 * (see {@code docs/SECURITY.md}). This scanner catches the obvious cases early and gives the
 * student a clear message instead of a mysterious failure.
 *
 * <p>The scanner works on tokens, never on raw text, so words inside strings and comments do not
 * trigger it, and Unicode-escape tricks are already translated by the tokenizer.
 */
public final class SafetyScanner {

    /** One problem found: the line, the offending word and why it is blocked. */
    public record Issue(int line, String word, String reason) {
        @Override
        public String toString() {
            return "Line " + line + ": '" + word + "' is not allowed (" + reason + ").";
        }
    }

    private static final String FILES = "programs here cannot read or write files";
    private static final String NETWORK = "programs here cannot use the network";
    private static final String PROCESSES = "programs here cannot start other programs or control the JVM";
    private static final String REFLECTION = "reflection and class loading are disabled";
    private static final String SYSTEM = "programs here cannot read server settings";
    private static final String THREADS = "threads are disabled in this lab";
    private static final String NATIVE = "native code is disabled";

    /** Packages that are blocked completely, whether imported or written out in full. */
    private static final Map<String, String> BLOCKED_PACKAGES = Map.ofEntries(
            Map.entry("java.net", NETWORK),
            Map.entry("java.nio.file", FILES),
            Map.entry("java.nio.channels", FILES),
            Map.entry("java.lang.reflect", REFLECTION),
            Map.entry("java.lang.invoke", REFLECTION),
            Map.entry("java.lang.instrument", REFLECTION),
            Map.entry("java.lang.management", PROCESSES),
            Map.entry("java.util.concurrent", THREADS),
            Map.entry("javax.script", PROCESSES),
            Map.entry("javax.tools", PROCESSES),
            Map.entry("java.rmi", NETWORK),
            Map.entry("jdk.internal", REFLECTION),
            Map.entry("jdk.jshell", PROCESSES),
            Map.entry("sun.misc", REFLECTION),
            Map.entry("sun.reflect", REFLECTION),
            Map.entry("com.sun", REFLECTION));

    /**
     * Class names blocked wherever they appear. These live in {@code java.lang} (usable without
     * an import) or in {@code java.io} (which students import with {@code java.io.*} for
     * BufferedReader, so the package itself cannot be blocked).
     */
    private static final Map<String, String> BLOCKED_NAMES = Map.ofEntries(
            Map.entry("Runtime", PROCESSES),
            Map.entry("ProcessBuilder", PROCESSES),
            Map.entry("ProcessHandle", PROCESSES),
            Map.entry("ClassLoader", REFLECTION),
            Map.entry("ModuleLayer", REFLECTION),
            Map.entry("SecurityManager", PROCESSES),
            Map.entry("StackWalker", REFLECTION),
            Map.entry("Thread", THREADS),
            Map.entry("ThreadGroup", THREADS),
            Map.entry("File", FILES),
            Map.entry("FileDescriptor", FILES),
            Map.entry("FileInputStream", FILES),
            Map.entry("FileOutputStream", FILES),
            Map.entry("FileReader", FILES),
            Map.entry("FileWriter", FILES),
            Map.entry("RandomAccessFile", FILES));

    /** Methods blocked when called on anything, e.g. {@code Class.forName(...)}. */
    private static final Map<String, String> BLOCKED_METHODS = Map.ofEntries(
            Map.entry("forName", REFLECTION),
            Map.entry("getDeclaredMethod", REFLECTION),
            Map.entry("getDeclaredMethods", REFLECTION),
            Map.entry("getDeclaredField", REFLECTION),
            Map.entry("getDeclaredFields", REFLECTION),
            Map.entry("getDeclaredConstructor", REFLECTION),
            Map.entry("getDeclaredConstructors", REFLECTION),
            Map.entry("getMethod", REFLECTION),
            Map.entry("getMethods", REFLECTION),
            Map.entry("getField", REFLECTION),
            Map.entry("getConstructor", REFLECTION),
            Map.entry("setAccessible", REFLECTION),
            Map.entry("getClassLoader", REFLECTION),
            Map.entry("getModule", REFLECTION),
            Map.entry("getResource", FILES),
            Map.entry("getResourceAsStream", FILES),
            Map.entry("parallelStream", THREADS),
            Map.entry("parallel", THREADS));

    /** Methods of {@code System} that are blocked. {@code System.out} and {@code System.in} are fine. */
    private static final Set<String> BLOCKED_SYSTEM_METHODS = Set.of(
            "getenv", "getProperty", "getProperties", "setProperty", "setProperties", "clearProperty",
            "load", "loadLibrary", "mapLibraryName", "setSecurityManager");

    private SafetyScanner() {
    }

    public static List<Issue> scan(List<Token> tokens) {
        List<Issue> issues = new ArrayList<>();
        Set<String> alreadyReported = new LinkedHashSet<>();

        for (int i = 0; i < tokens.size(); i++) {
            Token token = tokens.get(i);
            if (token.is("native")) {
                report(issues, alreadyReported, token, NATIVE);
                continue;
            }
            if (!token.isIdentifier()) {
                continue;
            }
            boolean startsDottedName = i == 0 || !tokens.get(i - 1).is(".");
            if (startsDottedName) {
                String dotted = dottedNameStartingAt(tokens, i);
                for (Map.Entry<String, String> blocked : BLOCKED_PACKAGES.entrySet()) {
                    if (dotted.equals(blocked.getKey()) || dotted.startsWith(blocked.getKey() + ".")) {
                        report(issues, alreadyReported, new Token(token.type(), dotted, token.line()), blocked.getValue());
                    }
                }
            }
            String word = token.text();
            if (BLOCKED_NAMES.containsKey(word)) {
                report(issues, alreadyReported, token, BLOCKED_NAMES.get(word));
            }
            boolean calledAsMethod = i > 0 && tokens.get(i - 1).is(".") && i + 1 < tokens.size() && tokens.get(i + 1).is("(");
            if (calledAsMethod && BLOCKED_METHODS.containsKey(word)) {
                report(issues, alreadyReported, token, BLOCKED_METHODS.get(word));
            }
            boolean onSystem = i >= 2 && tokens.get(i - 1).is(".") && tokens.get(i - 2).is("System");
            if (onSystem && BLOCKED_SYSTEM_METHODS.contains(word)) {
                report(issues, alreadyReported, new Token(token.type(), "System." + word, token.line()), SYSTEM);
            }
        }
        return issues;
    }

    /** Joins {@code java . nio . file . Files} into {@code "java.nio.file.Files"}. */
    private static String dottedNameStartingAt(List<Token> tokens, int start) {
        StringBuilder name = new StringBuilder(tokens.get(start).text());
        int i = start + 1;
        while (i + 1 < tokens.size() && tokens.get(i).is(".") && tokens.get(i + 1).isIdentifier()) {
            name.append('.').append(tokens.get(i + 1).text());
            i += 2;
        }
        return name.toString();
    }

    private static void report(List<Issue> issues, Set<String> alreadyReported, Token token, String reason) {
        String key = token.line() + ":" + token.text();
        if (alreadyReported.add(key)) {
            issues.add(new Issue(token.line(), token.text(), reason));
        }
    }
}
