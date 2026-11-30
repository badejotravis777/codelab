package com.codelab.web.form;

import com.codelab.domain.Assignment;
import com.codelab.domain.TestCase;
import com.codelab.grading.ComparisonMode;
import com.codelab.service.AssignmentDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * The create/edit assignment page. {@code @Valid} on the list makes Spring check every test row too.
 *
 * <p>The deadline is a {@link LocalDateTime} (a date and time with no time zone), because that is
 * what the browser's date picker sends. {@link #toDetails(ZoneId)} attaches the school's time zone.
 */
public class AssignmentForm {

    @NotBlank(message = "Give the assignment a title")
    @Size(max = 150)
    private String title = "";

    @Size(max = 20000)
    private String instructions = "";

    @Size(max = 65536)
    private String starterCode = "";

    @NotNull(message = "Choose a deadline")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime dueAt;

    @NotNull
    @DecimalMin(value = "0.5", message = "At least 0.5 seconds")
    @DecimalMax(value = "10", message = "At most 10 seconds")
    private Double timeLimitSeconds = 2.0;

    @NotNull
    private ComparisonMode comparisonMode = ComparisonMode.IGNORE_TRAILING_SPACES;

    private boolean allowLate;

    @Valid
    @Size(min = 1, max = Assignment.MAX_TESTS, message = "Add between 1 and " + Assignment.MAX_TESTS + " tests")
    private List<TestCaseForm> tests = new ArrayList<>();

    /** A new, empty form with a sensible deadline and one sample test row. */
    public static AssignmentForm blank(ZoneId zone) {
        AssignmentForm form = new AssignmentForm();
        form.dueAt = LocalDateTime.now(zone).plusDays(7).withHour(23).withMinute(59).truncatedTo(ChronoUnit.MINUTES);
        form.starterCode = """
                import java.util.Scanner;

                public class Main {
                    public static void main(String[] args) {
                        Scanner in = new Scanner(System.in);
                        // Write your solution here
                    }
                }
                """;
        form.tests.add(new TestCaseForm("Example", "", "", 1, false));
        return form;
    }

    /** Fills the form from an existing assignment, for editing. */
    public static AssignmentForm from(Assignment assignment, ZoneId zone) {
        AssignmentForm form = new AssignmentForm();
        form.title = assignment.getTitle();
        form.instructions = assignment.getInstructions();
        form.starterCode = assignment.getStarterCode();
        form.dueAt = LocalDateTime.ofInstant(assignment.getDueAt(), zone);
        form.timeLimitSeconds = assignment.getTimeLimit().toMillis() / 1000.0;
        form.comparisonMode = assignment.getComparisonMode();
        form.allowLate = assignment.isAllowLate();
        for (TestCase test : assignment.getTests()) {
            form.tests.add(new TestCaseForm(test.getName(), test.getInput(), test.getExpectedOutput(),
                    test.getPoints(), test.isHidden()));
        }
        return form;
    }

    public AssignmentDetails toDetails(ZoneId zone) {
        List<AssignmentDetails.TestDetails> testDetails = tests.stream()
                .map(t -> new AssignmentDetails.TestDetails(t.getName(), t.getInput(), t.getExpectedOutput(),
                        t.getPoints(), t.isHidden()))
                .toList();
        return new AssignmentDetails(title, instructions, starterCode, dueAt.atZone(zone).toInstant(),
                Duration.ofMillis(Math.round(timeLimitSeconds * 1000)), comparisonMode, allowLate, testDetails);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getInstructions() {
        return instructions;
    }

    public void setInstructions(String instructions) {
        this.instructions = instructions;
    }

    public String getStarterCode() {
        return starterCode;
    }

    public void setStarterCode(String starterCode) {
        this.starterCode = starterCode;
    }

    public LocalDateTime getDueAt() {
        return dueAt;
    }

    public void setDueAt(LocalDateTime dueAt) {
        this.dueAt = dueAt;
    }

    public Double getTimeLimitSeconds() {
        return timeLimitSeconds;
    }

    public void setTimeLimitSeconds(Double timeLimitSeconds) {
        this.timeLimitSeconds = timeLimitSeconds;
    }

    public ComparisonMode getComparisonMode() {
        return comparisonMode;
    }

    public void setComparisonMode(ComparisonMode comparisonMode) {
        this.comparisonMode = comparisonMode;
    }

    public boolean isAllowLate() {
        return allowLate;
    }

    public void setAllowLate(boolean allowLate) {
        this.allowLate = allowLate;
    }

    public List<TestCaseForm> getTests() {
        return tests;
    }

    public void setTests(List<TestCaseForm> tests) {
        this.tests = tests;
    }
}
