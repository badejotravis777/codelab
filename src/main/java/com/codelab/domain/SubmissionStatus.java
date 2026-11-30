package com.codelab.domain;

/** Where a submission is in its life: waiting, being graded, or finished (in one of four ways). */
public enum SubmissionStatus {

    QUEUED("Waiting to be graded", false),
    RUNNING("Being graded", false),
    GRADED("Graded", true),
    COMPILE_ERROR("Did not compile", true),
    REJECTED("Not accepted", true),
    ERROR("Grading failed", true);

    private final String label;
    private final boolean finished;

    SubmissionStatus(String label, boolean finished) {
        this.label = label;
        this.finished = finished;
    }

    public String label() {
        return label;
    }

    public boolean isFinished() {
        return finished;
    }
}
