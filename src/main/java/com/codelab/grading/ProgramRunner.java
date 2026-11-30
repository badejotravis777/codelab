package com.codelab.grading;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Runs a compiled student program in a <b>separate process</b> with strict limits.
 *
 * <p>Running it separately means that if the student's code crashes, loops forever or eats all
 * its memory, only that process suffers; CodeLab itself keeps running. The limits:
 * <ul>
 *   <li><b>time</b>: the process is killed when the time limit runs out;</li>
 *   <li><b>memory</b>: {@code -Xmx} caps the Java heap;</li>
 *   <li><b>output</b>: the process is killed if it prints more than the allowed amount;</li>
 *   <li><b>environment</b>: environment variables (which can hold passwords) are not passed on;</li>
 *   <li><b>modules</b>: only {@code java.base} is available (no networking HTTP client, no GUI, no SQL).</li>
 * </ul>
 * For full isolation (no file system, no network) configure a container prefix; see docs/SECURITY.md.
 */
public final class ProgramRunner {

    /** How a run ended. */
    public enum Ending { FINISHED, TIMED_OUT, OUTPUT_LIMIT }

    /** What happened during one run. */
    public record Result(Ending ending, int exitCode, String stdout, String stderr, long elapsedMillis) {
    }

    private static final int MAX_STDERR_BYTES = 16 * 1024;

    private final SandboxSettings settings;

    public ProgramRunner(SandboxSettings settings) {
        this.settings = settings;
    }

    public Result run(Path workDir, String mainClass, String input, Duration timeLimit)
            throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder(command(workDir, mainClass)).directory(workDir.toFile());
        keepOnlySafeEnvironment(builder.environment());

        long start = System.nanoTime();
        Process process = builder.start();

        // Read stdout and stderr at the same time as the program runs. If nobody reads them, the
        // program blocks once the operating system's buffer fills up, and would look "too slow".
        Capture stdout = new Capture(process.getInputStream(), settings.maxOutputBytes(), process);
        Capture stderr = new Capture(process.getErrorStream(), MAX_STDERR_BYTES, null);
        Thread feeder = Thread.ofVirtual().start(() -> feed(process.getOutputStream(), input));

        long limitMillis = timeLimit.plus(settings.startupAllowance()).toMillis();
        boolean finished = process.waitFor(limitMillis, TimeUnit.MILLISECONDS);
        if (!finished) {
            kill(process);
        }
        stdout.awaitEnd();
        stderr.awaitEnd();
        feeder.join(1000);
        long elapsed = (System.nanoTime() - start) / 1_000_000;

        Ending ending = stdout.overflowed() ? Ending.OUTPUT_LIMIT : finished ? Ending.FINISHED : Ending.TIMED_OUT;
        int exitCode = finished ? process.exitValue() : -1;
        return new Result(ending, exitCode, stdout.text(), stderr.text(), elapsed);
    }

    /** Builds the command line, for example {@code java -Xmx128m ... -cp . Main}. */
    List<String> command(Path workDir, String mainClass) {
        List<String> command = new ArrayList<>();
        for (String part : settings.commandPrefix()) {
            command.add(part.replace("{workdir}", workDir.toAbsolutePath().toString()));
        }
        command.add(settings.javaCommand());
        command.add("-Xmx" + settings.memoryMb() + "m");
        command.add("-Xss16m");                       // room for recursive solutions
        command.add("-XX:+UseSerialGC");              // one garbage-collector thread, fast start-up
        command.add("-XX:TieredStopAtLevel=1");       // quicker start-up for short programs
        command.add("-XX:ActiveProcessorCount=1");
        command.add("-XX:-UsePerfData");
        command.add("-Dfile.encoding=UTF-8");
        command.add("-Dstdout.encoding=UTF-8");
        command.add("-Duser.language=en");
        if (settings.limitModules()) {
            command.add("--limit-modules");
            command.add("java.base");
        }
        command.add("-cp");
        command.add(".");
        command.add(mainClass);
        return command;
    }

    /** Removes every environment variable except the few a JVM or container tool needs. */
    private static void keepOnlySafeEnvironment(Map<String, String> environment) {
        Map<String, String> kept = new HashMap<>();
        for (String name : List.of("PATH", "SystemRoot", "TEMP", "TMP")) {
            String value = environment.get(name);
            if (value != null) {
                kept.put(name, value);
            }
        }
        environment.clear();
        environment.putAll(kept);
        environment.put("LANG", "C.UTF-8");
    }

    private static void feed(OutputStream stdin, String input) {
        try (stdin) {
            stdin.write(input.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // The program exited without reading all its input. That is allowed.
        }
    }

    private static void kill(Process process) throws InterruptedException {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
        process.waitFor(2, TimeUnit.SECONDS);
    }

    /** Copies a stream into memory on a background thread, up to a byte limit. */
    private static final class Capture {
        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        private final Thread thread;
        private volatile boolean overflowed;

        Capture(InputStream stream, int limit, Process killOnOverflow) {
            this.thread = Thread.ofVirtual().start(() -> {
                byte[] chunk = new byte[8192];
                try (stream) {
                    int read;
                    while ((read = stream.read(chunk)) != -1) {
                        int room = limit - buffer.size();
                        buffer.write(chunk, 0, Math.min(read, Math.max(room, 0)));
                        if (read > room) {
                            overflowed = true;
                            if (killOnOverflow != null) {
                                killOnOverflow.descendants().forEach(ProcessHandle::destroyForcibly);
                                killOnOverflow.destroyForcibly();
                            }
                            break;
                        }
                    }
                } catch (IOException ignored) {
                    // The stream closes when the process is killed; whatever we read so far is kept.
                }
            });
        }

        void awaitEnd() throws InterruptedException {
            thread.join(5000);
        }

        boolean overflowed() {
            return overflowed;
        }

        String text() {
            return buffer.toString(StandardCharsets.UTF_8);
        }
    }
}
