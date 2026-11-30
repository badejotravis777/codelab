package com.codelab.grading;

import java.util.Objects;

/**
 * One test the lecturer wrote: feed {@code input} to the program, expect {@code expectedOutput}.
 *
 * @param name           shown to students, e.g. "Small numbers"
 * @param input          typed into the program, as if from the keyboard (System.in)
 * @param expectedOutput what the program should print (System.out)
 * @param points         marks awarded when this test passes
 */
public record TestSpec(String name, String input, String expectedOutput, int points) {

    public TestSpec {
        Objects.requireNonNull(name, "name");
        input = input == null ? "" : input;
        expectedOutput = expectedOutput == null ? "" : expectedOutput;
        if (points < 0) {
            throw new IllegalArgumentException("Points cannot be negative");
        }
    }
}
