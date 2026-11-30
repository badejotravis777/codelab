package com.codelab.grading;

import java.util.List;

/**
 * Everything the grader found out about one submission.
 *
 * @param status   whether the code compiled and ran, or why it did not
 * @param message  compiler errors, the reason a submission was rejected, or an empty string
 * @param outcomes one entry per test (empty unless the code compiled)
 */
public record GradingReport(Status status, String message, List<TestOutcome> outcomes) {

    public enum Status {
        /** Compiled, and every test was run. Individual tests may still have failed. */
        COMPLETED,
        /** The compiler rejected the code; {@link #message()} has the errors. */
        COMPILE_ERROR,
        /** Refused before compiling, e.g. it uses a blocked API or is too large. */
        REJECTED,
        /** Something went wrong on the server's side, not the student's. */
        SYSTEM_ERROR
    }

    public GradingReport {
        outcomes = List.copyOf(outcomes);
        message = message == null ? "" : message;
    }

    public static GradingReport completed(String warnings, List<TestOutcome> outcomes) {
        return new GradingReport(Status.COMPLETED, warnings, outcomes);
    }

    public static GradingReport compileError(String errors) {
        return new GradingReport(Status.COMPILE_ERROR, errors, List.of());
    }

    public static GradingReport rejected(String reason) {
        return new GradingReport(Status.REJECTED, reason, List.of());
    }

    public static GradingReport systemError(String problem) {
        return new GradingReport(Status.SYSTEM_ERROR, problem, List.of());
    }

    public int score() {
        return outcomes.stream().mapToInt(TestOutcome::pointsEarned).sum();
    }

    public long passedCount() {
        return outcomes.stream().filter(TestOutcome::passed).count();
    }
}
