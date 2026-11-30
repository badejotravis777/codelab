package com.codelab.service;

import com.codelab.grading.ComparisonMode;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Everything a lecturer fills in when creating or editing an assignment.
 *
 * <p>The web form is converted into this record before it reaches the service, so the service
 * does not depend on how the web page happens to be laid out.
 */
public record AssignmentDetails(
        String title,
        String instructions,
        String starterCode,
        Instant dueAt,
        Duration timeLimit,
        ComparisonMode comparisonMode,
        boolean allowLate,
        List<TestDetails> tests) {

    public record TestDetails(String name, String input, String expectedOutput, int points, boolean hidden) {
    }
}
