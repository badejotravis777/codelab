package com.codelab.domain;

import com.codelab.grading.GradingReport;
import com.codelab.grading.TestOutcome;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Code someone sent in for an assignment, and (once graded) how it did.
 *
 * <p>There are two kinds:
 * <ul>
 *   <li><b>Practice runs</b> ({@code practice = true}) are for checking work in progress. They do
 *       not count towards the grade. For students they run only the sample tests.</li>
 *   <li><b>Submissions</b> run every test, and the latest one is the student's grade.</li>
 * </ul>
 *
 * <p>A submission's state only changes through its methods ({@link #startGrading()},
 * {@link #recordResult}, ...). This keeps the rules in one place: for example, a score can only
 * be set together with the test results that justify it.
 */
@Entity
public class Submission {

    /** A test as it was when grading started; see {@link TestResult} for why we keep copies. */
    public record PlannedTest(String name, String input, String expectedOutput, int points, boolean hidden) {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "assignment_id")
    private Assignment assignment;

    @ManyToOne(optional = false)
    @JoinColumn(name = "student_id")
    private User student;

    @Column(name = "source_code", nullable = false, length = 65536)
    private String sourceCode;

    @Column(nullable = false)
    private boolean practice;

    /** True when only the sample tests are run (a student's practice run). */
    @Column(name = "samples_only", nullable = false)
    private boolean samplesOnly;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubmissionStatus status;

    @Column(nullable = false)
    private boolean late;

    @Column(nullable = false)
    private int score;

    @Column(name = "max_score", nullable = false)
    private int maxScore;

    @Column(name = "tests_passed", nullable = false)
    private int testsPassed;

    @Column(name = "tests_total", nullable = false)
    private int testsTotal;

    /** Compiler errors or the reason a submission was refused. */
    @Column(nullable = false, length = 20000)
    private String message;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "graded_at")
    private Instant gradedAt;

    @OneToMany(mappedBy = "submission", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<TestResult> results = new ArrayList<>();

    protected Submission() {
    }

    public Submission(Assignment assignment, User student, String sourceCode, boolean practice,
                      boolean samplesOnly, boolean late, Instant submittedAt) {
        this.assignment = assignment;
        this.student = student;
        this.sourceCode = sourceCode;
        this.practice = practice;
        this.samplesOnly = samplesOnly;
        this.late = late;
        this.submittedAt = submittedAt;
        this.status = SubmissionStatus.QUEUED;
        this.message = "";
    }

    /** The tests this submission should be graded against, as they are right now. */
    public List<PlannedTest> planTests() {
        List<TestCase> tests = samplesOnly ? assignment.getSampleTests() : assignment.getTests();
        return tests.stream()
                .map(t -> new PlannedTest(t.getName(), t.getInput(), t.getExpectedOutput(), t.getPoints(), t.isHidden()))
                .toList();
    }

    public void startGrading() {
        this.status = SubmissionStatus.RUNNING;
    }

    /** Stores the grader's report. {@code planned} must be the tests the report was produced from. */
    public void recordResult(GradingReport report, List<PlannedTest> planned, Instant now) {
        results.clear();
        List<TestOutcome> outcomes = report.outcomes();
        for (int i = 0; i < outcomes.size(); i++) {
            TestOutcome outcome = outcomes.get(i);
            PlannedTest test = planned.get(i);
            results.add(new TestResult(this, i + 1, test.name(), test.hidden(), test.points(), outcome.verdict(),
                    test.input(), test.expectedOutput(), outcome.actualOutput(), outcome.errorOutput(),
                    outcome.hint(), outcome.timeMillis()));
        }
        this.status = switch (report.status()) {
            case COMPLETED -> SubmissionStatus.GRADED;
            case COMPILE_ERROR -> SubmissionStatus.COMPILE_ERROR;
            case REJECTED -> SubmissionStatus.REJECTED;
            case SYSTEM_ERROR -> SubmissionStatus.ERROR;
        };
        this.message = Text.limit(report.message(), 20000);
        this.score = report.score();
        this.maxScore = planned.stream().mapToInt(PlannedTest::points).sum();
        this.testsPassed = (int) report.passedCount();
        this.testsTotal = planned.size();
        this.gradedAt = now;
    }

    public void recordFailure(String problem, Instant now) {
        results.clear();
        this.status = SubmissionStatus.ERROR;
        this.message = Text.limit(problem, 20000);
        this.score = 0;
        this.testsPassed = 0;
        this.gradedAt = now;
    }

    /** Puts the submission back in the queue, e.g. after the lecturer fixes a test. */
    public void requeue() {
        results.clear();
        this.status = SubmissionStatus.QUEUED;
        this.message = "";
        this.score = 0;
        this.testsPassed = 0;
        this.gradedAt = null;
    }

    /** The score as a whole-number percentage, e.g. 75. */
    public int getPercent() {
        return maxScore == 0 ? 0 : (int) Math.round(100.0 * score / maxScore);
    }

    public Long getId() {
        return id;
    }

    public Assignment getAssignment() {
        return assignment;
    }

    public User getStudent() {
        return student;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public boolean isPractice() {
        return practice;
    }

    public boolean isSamplesOnly() {
        return samplesOnly;
    }

    public SubmissionStatus getStatus() {
        return status;
    }

    public boolean isLate() {
        return late;
    }

    public int getScore() {
        return score;
    }

    public int getMaxScore() {
        return maxScore;
    }

    public int getTestsPassed() {
        return testsPassed;
    }

    public int getTestsTotal() {
        return testsTotal;
    }

    public String getMessage() {
        return message;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public Instant getGradedAt() {
        return gradedAt;
    }

    public List<TestResult> getResults() {
        return Collections.unmodifiableList(results);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Submission submission && id != null && id.equals(submission.id));
    }

    @Override
    public int hashCode() {
        return Submission.class.hashCode();
    }
}
