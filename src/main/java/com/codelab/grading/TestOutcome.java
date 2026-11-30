package com.codelab.grading;

/**
 * The result of running a program against one {@link TestSpec}.
 *
 * @param test         the test that was run
 * @param verdict      passed, wrong answer, crashed, ...
 * @param actualOutput what the program printed (possibly cut short)
 * @param errorOutput  what the program printed to System.err, e.g. an exception's stack trace
 * @param hint         a plain-English explanation of the first difference, empty when passed
 * @param timeMillis   how long the run took, in milliseconds
 */
public record TestOutcome(TestSpec test, Verdict verdict, String actualOutput, String errorOutput,
                          String hint, long timeMillis) {

    public boolean passed() {
        return verdict == Verdict.PASSED;
    }

    public int pointsEarned() {
        return passed() ? test.points() : 0;
    }
}
