package com.codelab.grading;

/** What happened when a program was run against one test. */
public enum Verdict {

    PASSED("Passed", "Correct output."),
    WRONG_ANSWER("Wrong answer", "The program ran, but printed something different from what was expected."),
    TIME_LIMIT_EXCEEDED("Too slow", "The program took too long. Check for a loop that never ends, or one waiting for input that never comes."),
    RUNTIME_ERROR("Crashed", "The program stopped with an error (an exception) before finishing."),
    OUTPUT_LIMIT_EXCEEDED("Too much output", "The program printed far more than expected, usually because of a loop that never ends.");

    private final String label;
    private final String explanation;

    Verdict(String label, String explanation) {
        this.label = label;
        this.explanation = explanation;
    }

    public String label() {
        return label;
    }

    public String explanation() {
        return explanation;
    }
}
