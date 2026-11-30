package com.codelab.grading;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OutputComparatorTest {

    @Test
    void lenientModeIgnoresTrailingSpacesAndBlankLinesAndLineEndings() {
        var result = OutputComparator.compare("15\nDone\n", "15   \r\nDone\n\n\n", ComparisonMode.IGNORE_TRAILING_SPACES);

        assertThat(result.matches()).isTrue();
    }

    @Test
    void exactModeStillAcceptsDifferentLineEndings() {
        assertThat(OutputComparator.compare("a\nb\n", "a\r\nb\r\n", ComparisonMode.EXACT).matches()).isTrue();
        assertThat(OutputComparator.compare("a\nb", "a \nb", ComparisonMode.EXACT).matches()).isFalse();
    }

    @Test
    void explainsTheFirstDifferentLine() {
        var result = OutputComparator.compare("1\n2\n3", "1\n2\n4", ComparisonMode.IGNORE_TRAILING_SPACES);

        assertThat(result.matches()).isFalse();
        assertThat(result.hint()).isEqualTo("Line 3: expected \"3\" but your program printed \"4\".");
    }

    @Test
    void pointsOutSpacingAndCaseDifferences() {
        assertThat(OutputComparator.compare("Sum = 5", "Sum=5", ComparisonMode.EXACT).hint())
                .contains("the only difference is spacing");
        assertThat(OutputComparator.compare("Grade: A", "grade: a", ComparisonMode.EXACT).hint())
                .contains("upper/lower case");
    }

    @Test
    void reportsMissingAndExtraLines() {
        assertThat(OutputComparator.compare("a\nb\nc", "a", ComparisonMode.IGNORE_TRAILING_SPACES).hint())
                .isEqualTo("Your program printed 1 line; the expected output has 3 lines. The first missing line is \"b\".");
        assertThat(OutputComparator.compare("a", "a\nz", ComparisonMode.IGNORE_TRAILING_SPACES).hint())
                .contains("The first extra line is \"z\"");
    }

    @Test
    void wordModeIgnoresAllSpacing() {
        assertThat(OutputComparator.compare("1 2 3", "1\n2    3\n", ComparisonMode.IGNORE_ALL_SPACING).matches()).isTrue();
        assertThat(OutputComparator.compare("1 2 3", "1 2", ComparisonMode.IGNORE_ALL_SPACING).matches()).isFalse();
    }
}
