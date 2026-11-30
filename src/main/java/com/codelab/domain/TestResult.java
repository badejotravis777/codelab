package com.codelab.domain;

import com.codelab.grading.Verdict;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * The outcome of one test for one submission.
 *
 * <p>It stores a <em>copy</em> of the test's name, input and expected output rather than a link to
 * the {@link TestCase}. If the lecturer later edits or deletes a test, old results still show
 * exactly what the student was graded against.
 */
@Entity
public class TestResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "submission_id")
    private Submission submission;

    @Column(nullable = false)
    private int position;

    @Column(name = "test_name", nullable = false, length = 100)
    private String testName;

    @Column(nullable = false)
    private boolean hidden;

    @Column(nullable = false)
    private int points;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Verdict verdict;

    @Column(nullable = false, length = 100000)
    private String input;

    @Column(name = "expected_output", nullable = false, length = 100000)
    private String expectedOutput;

    @Column(name = "actual_output", nullable = false, length = 70000)
    private String actualOutput;

    @Column(name = "error_output", nullable = false, length = 20000)
    private String errorOutput;

    @Column(nullable = false, length = 1000)
    private String hint;

    @Column(name = "time_millis", nullable = false)
    private long timeMillis;

    protected TestResult() {
    }

    TestResult(Submission submission, int position, String testName, boolean hidden, int points, Verdict verdict,
               String input, String expectedOutput, String actualOutput, String errorOutput, String hint, long timeMillis) {
        this.submission = submission;
        this.position = position;
        this.testName = Text.limit(testName, 100);
        this.hidden = hidden;
        this.points = points;
        this.verdict = verdict;
        this.input = Text.limit(input, 100000);
        this.expectedOutput = Text.limit(expectedOutput, 100000);
        this.actualOutput = Text.limit(actualOutput, 70000);
        this.errorOutput = Text.limit(errorOutput, 20000);
        this.hint = Text.limit(hint, 1000);
        this.timeMillis = timeMillis;
    }

    public boolean isPassed() {
        return verdict == Verdict.PASSED;
    }

    public int getPointsEarned() {
        return isPassed() ? points : 0;
    }

    public Long getId() {
        return id;
    }

    public int getPosition() {
        return position;
    }

    public String getTestName() {
        return testName;
    }

    public boolean isHidden() {
        return hidden;
    }

    public int getPoints() {
        return points;
    }

    public Verdict getVerdict() {
        return verdict;
    }

    public String getInput() {
        return input;
    }

    public String getExpectedOutput() {
        return expectedOutput;
    }

    public String getActualOutput() {
        return actualOutput;
    }

    public String getErrorOutput() {
        return errorOutput;
    }

    public String getHint() {
        return hint;
    }

    public long getTimeMillis() {
        return timeMillis;
    }
}
