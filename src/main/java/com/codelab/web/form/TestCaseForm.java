package com.codelab.web.form;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** One row of the "Tests" table on the assignment form. */
public class TestCaseForm {

    @NotBlank(message = "Give the test a name")
    @Size(max = 100)
    private String name = "";

    @Size(max = 100000)
    private String input = "";

    @Size(max = 100000)
    private String expectedOutput = "";

    @Min(value = 0, message = "Points cannot be negative")
    @Max(value = 100, message = "At most 100 points per test")
    private int points = 1;

    private boolean hidden;

    public TestCaseForm() {
    }

    public TestCaseForm(String name, String input, String expectedOutput, int points, boolean hidden) {
        this.name = name;
        this.input = input;
        this.expectedOutput = expectedOutput;
        this.points = points;
        this.hidden = hidden;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getInput() {
        return input;
    }

    public void setInput(String input) {
        this.input = input;
    }

    public String getExpectedOutput() {
        return expectedOutput;
    }

    public void setExpectedOutput(String expectedOutput) {
        this.expectedOutput = expectedOutput;
    }

    public int getPoints() {
        return points;
    }

    public void setPoints(int points) {
        this.points = points;
    }

    public boolean isHidden() {
        return hidden;
    }

    public void setHidden(boolean hidden) {
        this.hidden = hidden;
    }
}
