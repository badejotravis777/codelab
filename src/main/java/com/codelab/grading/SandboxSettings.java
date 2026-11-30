package com.codelab.grading;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * The limits and options used when compiling and running student code.
 *
 * <p>These come from {@code application.properties} (see {@code codelab.grading.*}), so a school
 * can tune them without changing any Java code.
 *
 * @param compileTimeout   the longest the compiler may take
 * @param startupAllowance extra time added to every test's limit, because starting a JVM is slow
 * @param memoryMb         maximum heap memory for the student's program
 * @param maxOutputBytes   the program is stopped if it prints more than this
 * @param maxSourceBytes   larger submissions are rejected before compiling
 * @param safetyScan       whether to reject code that uses blocked APIs (files, network, ...)
 * @param limitModules     compile and run with only the {@code java.base} module available
 * @param javaCommand      the {@code java} launcher; empty means "the one running CodeLab"
 * @param commandPrefix    words put in front of the java command, e.g. a {@code docker run} command.
 *                         {@code {workdir}} is replaced by the submission's folder.
 * @param workRoot         where temporary submission folders are created; empty means the system temp folder
 */
public record SandboxSettings(
        Duration compileTimeout,
        Duration startupAllowance,
        int memoryMb,
        int maxOutputBytes,
        int maxSourceBytes,
        boolean safetyScan,
        boolean limitModules,
        String javaCommand,
        List<String> commandPrefix,
        Path workRoot) {

    public SandboxSettings {
        Objects.requireNonNull(compileTimeout, "compileTimeout");
        Objects.requireNonNull(startupAllowance, "startupAllowance");
        if (memoryMb < 16) {
            throw new IllegalArgumentException("memoryMb must be at least 16");
        }
        if (maxOutputBytes < 1024 || maxSourceBytes < 1024) {
            throw new IllegalArgumentException("Output and source limits must be at least 1 KB");
        }
        javaCommand = javaCommand == null || javaCommand.isBlank() ? defaultJavaCommand() : javaCommand.trim();
        commandPrefix = commandPrefix == null ? List.of() : List.copyOf(commandPrefix);
        workRoot = workRoot == null ? Path.of(System.getProperty("java.io.tmpdir")) : workRoot;
    }

    /** Sensible defaults, used by tests and as the fallback for missing settings. */
    public static SandboxSettings defaults() {
        return new SandboxSettings(Duration.ofSeconds(20), Duration.ofSeconds(1), 128, 64 * 1024, 64 * 1024,
                true, true, null, List.of(), null);
    }

    /** The {@code java} launcher of the JDK that is running CodeLab right now. */
    private static String defaultJavaCommand() {
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        return Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java").toString();
    }
}
