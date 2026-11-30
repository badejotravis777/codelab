package com.codelab.domain;

import com.codelab.grading.TestSpec;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * One test of an assignment, as stored in the database.
 *
 * <p><b>Sample</b> tests ({@code hidden = false}) are shown to students so they understand the
 * task, and they can run them as often as they like. <b>Hidden</b> tests only run on a real
 * submission, so students cannot just print the expected answers.
 */
@Entity
public class TestCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "assignment_id")
    private Assignment assignment;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 100000)
    private String input;

    @Column(name = "expected_output", nullable = false, length = 100000)
    private String expectedOutput;

    @Column(nullable = false)
    private int points;

    @Column(nullable = false)
    private boolean hidden;

    protected TestCase() {
    }

    public TestCase(String name, String input, String expectedOutput, int points, boolean hidden) {
        this.name = name.strip();
        this.input = input == null ? "" : input;
        this.expectedOutput = expectedOutput == null ? "" : expectedOutput;
        this.points = points;
        this.hidden = hidden;
    }

    /** Called by {@link Assignment#replaceTests}; keeps both sides of the relationship in sync. */
    void attachTo(Assignment assignment, int position) {
        this.assignment = assignment;
        this.position = position;
    }

    /** Converts to the grading engine's own type, which knows nothing about databases. */
    public TestSpec toSpec() {
        return new TestSpec(name, input, expectedOutput, points);
    }

    public Long getId() {
        return id;
    }

    public Assignment getAssignment() {
        return assignment;
    }

    public int getPosition() {
        return position;
    }

    public String getName() {
        return name;
    }

    public String getInput() {
        return input;
    }

    public String getExpectedOutput() {
        return expectedOutput;
    }

    public int getPoints() {
        return points;
    }

    public boolean isHidden() {
        return hidden;
    }
}
