package com.codelab.domain;

import com.codelab.grading.ComparisonMode;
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

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A programming exercise: instructions, optional starter code, a deadline and a list of tests.
 *
 * <p>{@code @OneToMany} with {@code cascade = ALL} and {@code orphanRemoval = true} means the
 * tests belong to the assignment: saving the assignment saves its tests, and a test removed from
 * the list is deleted from the database.
 */
@Entity
public class Assignment {

    public static final int MAX_TESTS = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "course_id")
    private Course course;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 20000)
    private String instructions;

    @Column(name = "starter_code", nullable = false, length = 65536)
    private String starterCode;

    @Column(name = "due_at", nullable = false)
    private Instant dueAt;

    @Column(name = "time_limit_millis", nullable = false)
    private int timeLimitMillis;

    @Enumerated(EnumType.STRING)
    @Column(name = "comparison_mode", nullable = false, length = 30)
    private ComparisonMode comparisonMode;

    /** When true, submissions after the deadline are accepted but marked late. */
    @Column(name = "allow_late", nullable = false)
    private boolean allowLate;

    /** Students only see published assignments, so a lecturer can prepare one in advance. */
    @Column(nullable = false)
    private boolean published;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "assignment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<TestCase> tests = new ArrayList<>();

    protected Assignment() {
    }

    public Assignment(Course course, Instant createdAt) {
        this.course = course;
        this.createdAt = createdAt;
        this.instructions = "";
        this.starterCode = "";
        this.comparisonMode = ComparisonMode.IGNORE_TRAILING_SPACES;
        this.timeLimitMillis = 2000;
    }

    /** Updates every editable field at once, so an assignment is never left half-edited. */
    public void update(String title, String instructions, String starterCode, Instant dueAt,
                       Duration timeLimit, ComparisonMode comparisonMode, boolean allowLate) {
        this.title = title.strip();
        this.instructions = instructions == null ? "" : instructions.strip();
        this.starterCode = starterCode == null ? "" : starterCode.stripTrailing();
        this.dueAt = dueAt;
        this.timeLimitMillis = (int) timeLimit.toMillis();
        this.comparisonMode = comparisonMode;
        this.allowLate = allowLate;
    }

    /** Replaces all tests, numbering them in order. */
    public void replaceTests(List<TestCase> newTests) {
        if (newTests.size() > MAX_TESTS) {
            throw new IllegalArgumentException("An assignment can have at most " + MAX_TESTS + " tests");
        }
        tests.clear();
        for (TestCase test : newTests) {
            test.attachTo(this, tests.size() + 1);
            tests.add(test);
        }
    }

    /** True while students may still submit on time. */
    public boolean isOpen(Instant now) {
        return now.isBefore(dueAt);
    }

    public int getMaxScore() {
        return tests.stream().mapToInt(TestCase::getPoints).sum();
    }

    public List<TestCase> getSampleTests() {
        return tests.stream().filter(test -> !test.isHidden()).toList();
    }

    public Long getId() {
        return id;
    }

    public Course getCourse() {
        return course;
    }

    public String getTitle() {
        return title;
    }

    public String getInstructions() {
        return instructions;
    }

    public String getStarterCode() {
        return starterCode;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public Duration getTimeLimit() {
        return Duration.ofMillis(timeLimitMillis);
    }

    public ComparisonMode getComparisonMode() {
        return comparisonMode;
    }

    public boolean isAllowLate() {
        return allowLate;
    }

    public boolean isPublished() {
        return published;
    }

    public void setPublished(boolean published) {
        this.published = published;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<TestCase> getTests() {
        return Collections.unmodifiableList(tests);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Assignment assignment && id != null && id.equals(assignment.id));
    }

    @Override
    public int hashCode() {
        return Assignment.class.hashCode();
    }
}
