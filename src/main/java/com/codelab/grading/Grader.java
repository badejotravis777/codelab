package com.codelab.grading;

import com.codelab.source.JavaTokenizer;
import com.codelab.source.Token;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Grades one submission from start to finish. This is the heart of CodeLab:
 *
 * <ol>
 *   <li><b>Check size</b>: refuse giant submissions.</li>
 *   <li><b>Safety scan</b>: refuse code that uses blocked APIs ({@link SafetyScanner}).</li>
 *   <li><b>Find the entry point</b>: which class has {@code main} ({@link EntryPointFinder}).</li>
 *   <li><b>Compile</b> into a fresh temporary folder ({@link JavaSourceCompiler}).</li>
 *   <li><b>Run every test</b> in its own process with limits ({@link ProgramRunner}) and
 *       compare the output ({@link OutputComparator}).</li>
 *   <li><b>Clean up</b> the temporary folder, whatever happened.</li>
 * </ol>
 *
 * <p>This class knows nothing about the web, the database or Spring. It takes text in and gives a
 * {@link GradingReport} back, which makes it easy to test and to reuse (for example from a
 * command-line tool).
 */
public final class Grader implements AutoCloseable {

    /** Stack traces are trimmed to this many lines; students need the top, not all 40 lines. */
    private static final int MAX_ERROR_LINES = 12;

    private final SandboxSettings settings;
    private final JavaSourceCompiler compiler;
    private final ProgramRunner runner;

    public Grader(SandboxSettings settings) {
        this.settings = settings;
        this.compiler = new JavaSourceCompiler(settings);
        this.runner = new ProgramRunner(settings);
    }

    public GradingReport grade(String source, List<TestSpec> tests, Duration timeLimit, ComparisonMode mode) {
        int size = source.getBytes(StandardCharsets.UTF_8).length;
        if (size > settings.maxSourceBytes()) {
            return GradingReport.rejected("Your code is " + kilobytes(size) + " KB; the limit is "
                    + kilobytes(settings.maxSourceBytes()) + " KB.");
        }

        List<Token> tokens = JavaTokenizer.tokenize(source);
        if (settings.safetyScan()) {
            List<SafetyScanner.Issue> issues = SafetyScanner.scan(tokens);
            if (!issues.isEmpty()) {
                return GradingReport.rejected(issues.stream().map(SafetyScanner.Issue::toString)
                        .collect(Collectors.joining("\n")));
            }
        }

        EntryPoint entry;
        try {
            entry = EntryPointFinder.find(tokens);
        } catch (EntryPointFinder.NoEntryPointException e) {
            return GradingReport.compileError(e.getMessage());
        }

        Path workDir = null;
        try {
            Files.createDirectories(settings.workRoot());
            workDir = Files.createTempDirectory(settings.workRoot(), "codelab-");
            allowOthersToRead(workDir);
            JavaSourceCompiler.Result compiled = compiler.compile(source, entry, workDir);
            if (!compiled.success()) {
                return GradingReport.compileError(compiled.messages());
            }
            List<TestOutcome> outcomes = new ArrayList<>();
            for (TestSpec test : tests) {
                outcomes.add(runTest(test, entry, workDir, timeLimit, mode));
            }
            return GradingReport.completed(compiled.messages(), outcomes);
        } catch (IOException e) {
            return GradingReport.systemError("The grader could not prepare or run your program: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return GradingReport.systemError("Grading was interrupted because the server is shutting down.");
        } finally {
            deleteQuietly(workDir);
        }
    }

    private TestOutcome runTest(TestSpec test, EntryPoint entry, Path workDir, Duration timeLimit, ComparisonMode mode)
            throws IOException, InterruptedException {
        ProgramRunner.Result run = runner.run(workDir, entry.qualifiedMainClass(), test.input(), timeLimit);
        String errors = trimLines(run.stderr(), MAX_ERROR_LINES);

        return switch (run.ending()) {
            case TIMED_OUT -> new TestOutcome(test, Verdict.TIME_LIMIT_EXCEEDED, run.stdout(), errors,
                    "Stopped after " + seconds(timeLimit) + ".", run.elapsedMillis());
            case OUTPUT_LIMIT -> new TestOutcome(test, Verdict.OUTPUT_LIMIT_EXCEEDED, run.stdout(), errors,
                    "Stopped after printing more than " + kilobytes(settings.maxOutputBytes()) + " KB.", run.elapsedMillis());
            case FINISHED -> {
                if (run.exitCode() != 0) {
                    yield new TestOutcome(test, Verdict.RUNTIME_ERROR, run.stdout(), errors,
                            describeCrash(run.stderr(), run.exitCode()), run.elapsedMillis());
                }
                OutputComparator.Comparison comparison = OutputComparator.compare(test.expectedOutput(), run.stdout(), mode);
                Verdict verdict = comparison.matches() ? Verdict.PASSED : Verdict.WRONG_ANSWER;
                yield new TestOutcome(test, verdict, run.stdout(), errors, comparison.hint(), run.elapsedMillis());
            }
        };
    }

    /**
     * Turns a stack trace such as
     * <pre>
     * Exception in thread "main" java.lang.ArithmeticException: / by zero
     *     at Main.main(Main.java:7)
     * </pre>
     * into the short hint {@code "ArithmeticException: / by zero (line 7)"}.
     */
    static String describeCrash(String stderr, int exitCode) {
        if (stderr.contains("java.lang.OutOfMemoryError")) {
            return "Your program ran out of memory.";
        }
        if (stderr.contains("java.lang.StackOverflowError")) {
            return "Your program recursed too deeply (StackOverflowError). Check that your recursion has a base case.";
        }
        if (stderr.contains("java.util.NoSuchElementException") && stderr.contains("Scanner")) {
            return "Your program tried to read more input than the test provides (NoSuchElementException).";
        }
        String exception = null;
        String lineNumber = null;
        for (String line : stderr.split("\n")) {
            String trimmed = line.strip();
            if (exception == null && trimmed.startsWith("Exception in thread")) {
                exception = trimmed.replaceFirst("^Exception in thread \"[^\"]*\" ", "")
                        .replaceFirst("^java\\.(lang|util|io)\\.", "");
            } else if (exception != null && lineNumber == null && trimmed.startsWith("at ") && trimmed.contains(".java:")) {
                lineNumber = trimmed.replaceAll(".*\\.java:(\\d+)\\).*", "$1");
            }
        }
        if (exception == null) {
            return "Your program stopped with exit code " + exitCode + ".";
        }
        return lineNumber != null && lineNumber.chars().allMatch(Character::isDigit)
                ? exception + " (line " + lineNumber + ")"
                : exception;
    }

    private static String seconds(Duration duration) {
        double seconds = duration.toMillis() / 1000.0;
        String number = seconds == Math.floor(seconds) ? String.valueOf((long) seconds) : String.valueOf(seconds);
        return number + (seconds == 1 ? " second" : " seconds");
    }

    private static String trimLines(String text, int maxLines) {
        String[] lines = text.split("\n");
        if (lines.length <= maxLines) {
            return text;
        }
        return String.join("\n", List.of(lines).subList(0, maxLines)) + "\n... (" + (lines.length - maxLines) + " more lines)";
    }

    /**
     * Temporary folders are created readable by their owner only. When programs run in a
     * container as an unprivileged user (see docs/SECURITY.md), that user must be able to read
     * the compiled classes, so the folder is opened up to read-and-enter (rwxr-xr-x). Nothing in
     * it is secret: it holds the student's code for the few seconds grading takes.
     */
    private static void allowOthersToRead(Path folder) throws IOException {
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            Files.setPosixFilePermissions(folder, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
    }

    private static String kilobytes(int bytes) {
        return String.valueOf(Math.max(1, Math.round(bytes / 1024.0)));
    }

    private static void deleteQuietly(Path folder) {
        if (folder == null) {
            return;
        }
        try (Stream<Path> paths = Files.walk(folder)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException ignored) {
            // Leftover temp files are harmless; the operating system cleans its temp folder.
        }
    }

    @Override
    public void close() {
        compiler.close();
    }
}
