package com.codelab.grading;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Compiles a student's source file using the Java compiler built into the JDK
 * ({@code javax.tools.JavaCompiler}), the same compiler {@code javac} uses.
 *
 * <p>Compiling inside our own process is much faster than starting {@code javac} as a separate
 * program. Compiling is safe: it only reads the source and writes {@code .class} files. We turn
 * off annotation processing ({@code -proc:none}), the one compiler feature that could run code.
 */
public final class JavaSourceCompiler implements AutoCloseable {

    /** The outcome: did it compile, and the compiler's messages formatted for students. */
    public record Result(boolean success, String messages) {
    }

    private final SandboxSettings settings;
    private final JavaCompiler javac;
    /** Compiles run on these threads so that a pathological input cannot hang the grader forever. */
    private final ExecutorService compileThreads = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "codelab-compiler");
        thread.setDaemon(true);
        return thread;
    });

    public JavaSourceCompiler(SandboxSettings settings) {
        this.settings = settings;
        this.javac = ToolProvider.getSystemJavaCompiler();
        if (javac == null) {
            throw new IllegalStateException("No Java compiler found. CodeLab must run on a JDK "
                    + "(Java Development Kit), not just a JRE.");
        }
    }

    public Result compile(String source, EntryPoint entry, Path workDir) throws IOException {
        Path sourceFile = workDir.resolve(entry.fileName());
        Files.writeString(sourceFile, source, StandardCharsets.UTF_8);

        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        StringWriter extraOutput = new StringWriter();
        List<String> options = new ArrayList<>(List.of(
                "-d", workDir.toString(),
                "-classpath", workDir.toString(),  // never the server's own libraries
                "-sourcepath", workDir.toString(),
                "-encoding", "UTF-8",
                "-proc:none",                       // no annotation processors: they could run code
                "-implicit:none",
                "-Xmaxerrs", "25"));
        if (settings.limitModules()) {
            options.addAll(List.of("--limit-modules", "java.base"));
        }

        try (StandardJavaFileManager files = javac.getStandardFileManager(diagnostics, Locale.ENGLISH, StandardCharsets.UTF_8)) {
            Iterable<? extends JavaFileObject> units = files.getJavaFileObjects(sourceFile);
            JavaCompiler.CompilationTask task = javac.getTask(extraOutput, files, diagnostics, options, null, units);
            Future<Boolean> running = compileThreads.submit(task::call);
            boolean ok;
            try {
                ok = running.get(settings.compileTimeout().toMillis(), TimeUnit.MILLISECONDS);
            } catch (TimeoutException e) {
                running.cancel(true);
                return new Result(false, "Compiling took longer than " + settings.compileTimeout().toSeconds()
                        + " seconds, so it was stopped. Please simplify your code.");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return new Result(false, "Compiling was interrupted. Please submit again.");
            } catch (ExecutionException e) {
                return new Result(false, "The compiler failed unexpectedly: " + e.getCause());
            }
            return new Result(ok, format(diagnostics.getDiagnostics(), source) + extraOutput);
        }
    }

    /**
     * Turns compiler diagnostics into messages like:
     * <pre>
     * Line 5: error: ';' expected
     *     int total = 0
     *                  ^
     * </pre>
     */
    static String format(List<Diagnostic<? extends JavaFileObject>> diagnostics, String source) {
        String[] lines = source.replace("\r\n", "\n").split("\n", -1);
        StringBuilder out = new StringBuilder();
        for (Diagnostic<? extends JavaFileObject> d : diagnostics) {
            String kind = switch (d.getKind()) {
                case ERROR -> "error";
                case WARNING, MANDATORY_WARNING -> "warning";
                default -> "note";
            };
            long line = d.getLineNumber();
            out.append(line > 0 ? "Line " + line + ": " : "").append(kind).append(": ")
                    .append(d.getMessage(Locale.ENGLISH)).append('\n');
            if (line > 0 && line <= lines.length) {
                String code = lines[(int) line - 1].replace('\t', ' ');
                out.append("    ").append(code).append('\n');
                long column = d.getColumnNumber();
                if (column > 0 && column <= code.length() + 1) {
                    out.append("    ").append(" ".repeat((int) column - 1)).append("^\n");
                }
            }
        }
        return out.toString();
    }

    @Override
    public void close() {
        compileThreads.shutdownNow();
    }
}
