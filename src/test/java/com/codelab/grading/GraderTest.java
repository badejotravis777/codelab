package com.codelab.grading;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.FileSystems;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * These tests really compile and run Java programs, exactly as CodeLab does for students.
 * Each one takes a second or so because every test case starts a new JVM.
 */
class GraderTest {

    private static Grader grader;

    private static final List<TestSpec> ADDITION_TESTS = List.of(
            new TestSpec("Small numbers", "2 3\n", "5\n", 5),
            new TestSpec("Negative numbers", "-4 1\n", "-3\n", 5));

    @BeforeAll
    static void createGrader() {
        grader = new Grader(SandboxSettings.defaults());
    }

    @AfterAll
    static void closeGrader() {
        grader.close();
    }

    private static GradingReport grade(String source, List<TestSpec> tests) {
        return grader.grade(source, tests, Duration.ofSeconds(2), ComparisonMode.IGNORE_TRAILING_SPACES);
    }

    @Test
    void correctProgramPassesEveryTest() {
        GradingReport report = grade("""
                import java.util.Scanner;

                public class Main {
                    public static void main(String[] args) {
                        Scanner in = new Scanner(System.in);
                        int a = in.nextInt();
                        int b = in.nextInt();
                        System.out.println(a + b);
                    }
                }
                """, ADDITION_TESTS);

        assertThat(report.status()).isEqualTo(GradingReport.Status.COMPLETED);
        assertThat(report.outcomes()).allMatch(TestOutcome::passed);
        assertThat(report.score()).isEqualTo(10);
    }

    @Test
    void wrongProgramGetsAHelpfulHint() {
        GradingReport report = grade("""
                import java.util.Scanner;
                class Adder {
                    public static void main(String[] args) {
                        Scanner in = new Scanner(System.in);
                        int a = in.nextInt(), b = in.nextInt();
                        System.out.println(Math.abs(a) + Math.abs(b));
                    }
                }
                """, ADDITION_TESTS);

        assertThat(report.outcomes().get(0).verdict()).isEqualTo(Verdict.PASSED);
        TestOutcome negative = report.outcomes().get(1);
        assertThat(negative.verdict()).isEqualTo(Verdict.WRONG_ANSWER);
        assertThat(negative.hint()).isEqualTo("Line 1: expected \"-3\" but your program printed \"5\".");
        assertThat(report.score()).isEqualTo(5);
    }

    @Test
    void compileErrorsPointAtTheLine() {
        GradingReport report = grade("""
                public class Main {
                    public static void main(String[] args) {
                        int total = 0
                        System.out.println(total);
                    }
                }
                """, ADDITION_TESTS);

        assertThat(report.status()).isEqualTo(GradingReport.Status.COMPILE_ERROR);
        assertThat(report.message()).contains("Line 3: error: ';' expected").contains("int total = 0");
        assertThat(report.score()).isZero();
    }

    @Test
    void infiniteLoopIsStoppedByTheTimeLimit() {
        GradingReport report = grade("""
                public class Main {
                    public static void main(String[] args) {
                        while (true) { }
                    }
                }
                """, List.of(new TestSpec("Loop", "", "done", 1)));

        assertThat(report.outcomes().get(0).verdict()).isEqualTo(Verdict.TIME_LIMIT_EXCEEDED);
    }

    @Test
    void crashIsReportedWithTheExceptionAndLine() {
        GradingReport report = grade("""
                public class Main {
                    public static void main(String[] args) {
                        int zero = 0;
                        System.out.println(10 / zero);
                    }
                }
                """, List.of(new TestSpec("Divide", "", "0", 1)));

        TestOutcome outcome = report.outcomes().get(0);
        assertThat(outcome.verdict()).isEqualTo(Verdict.RUNTIME_ERROR);
        assertThat(outcome.hint()).isEqualTo("ArithmeticException: / by zero (line 4)");
    }

    @Test
    void endlessPrintingIsStoppedByTheOutputLimit() {
        GradingReport report = grade("""
                public class Main {
                    public static void main(String[] args) {
                        while (true) System.out.println("spam spam spam spam spam spam");
                    }
                }
                """, List.of(new TestSpec("Spam", "", "x", 1)));

        assertThat(report.outcomes().get(0).verdict()).isEqualTo(Verdict.OUTPUT_LIMIT_EXCEEDED);
    }

    @Test
    void blockedCodeIsRejectedBeforeItRuns() {
        GradingReport report = grade("""
                public class Main {
                    public static void main(String[] args) throws Exception {
                        Runtime.getRuntime().exec("ls");
                    }
                }
                """, ADDITION_TESTS);

        assertThat(report.status()).isEqualTo(GradingReport.Status.REJECTED);
        assertThat(report.message()).contains("Line 3: 'Runtime' is not allowed");
    }

    @Test
    void studentProgramCannotSeeServerEnvironmentVariables() {
        // Even with the safety scan switched off, environment variables are not passed to the program.
        SandboxSettings noScan = new SandboxSettings(Duration.ofSeconds(20), Duration.ofSeconds(1), 128,
                64 * 1024, 64 * 1024, false, true, null, List.of(), null);
        try (Grader unscanned = new Grader(noScan)) {
            GradingReport report = unscanned.grade("""
                    public class Main {
                        public static void main(String[] args) {
                            System.out.println(System.getenv().containsKey("HOME") || System.getenv().containsKey("USER"));
                        }
                    }
                    """, List.of(new TestSpec("Env", "", "false", 1)), Duration.ofSeconds(2), ComparisonMode.EXACT);

            assertThat(report.outcomes().get(0).verdict()).isEqualTo(Verdict.PASSED);
        }
    }

    @Test
    void otherUsersCanReadTheCompiledProgram() {
        // Found while testing the Docker sandbox: temp folders are owner-only by default, so a
        // container running as the unprivileged "nobody" user could not load the student's class.
        Assumptions.assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        SandboxSettings noScan = new SandboxSettings(Duration.ofSeconds(20), Duration.ofSeconds(1), 128,
                64 * 1024, 64 * 1024, false, true, null, List.of(), null);
        try (Grader unscanned = new Grader(noScan)) {
            GradingReport report = unscanned.grade("""
                    import java.nio.file.*;
                    import java.nio.file.attribute.PosixFilePermission;
                    public class Main {
                        public static void main(String[] args) throws Exception {
                            var permissions = Files.getPosixFilePermissions(Path.of("."));
                            System.out.println(permissions.contains(PosixFilePermission.OTHERS_READ)
                                    && permissions.contains(PosixFilePermission.OTHERS_EXECUTE));
                        }
                    }
                    """, List.of(new TestSpec("Folder is readable", "", "true", 1)), Duration.ofSeconds(2), ComparisonMode.EXACT);

            assertThat(report.outcomes().get(0).verdict()).isEqualTo(Verdict.PASSED);
        }
    }

    @Test
    void readingMoreInputThanGivenIsExplained() {
        GradingReport report = grade("""
                import java.util.Scanner;
                public class Main {
                    public static void main(String[] args) {
                        Scanner in = new Scanner(System.in);
                        System.out.println(in.nextInt() + in.nextInt() + in.nextInt());
                    }
                }
                """, List.of(new TestSpec("Two numbers only", "1 2", "3", 1)));

        assertThat(report.outcomes().get(0).hint()).contains("read more input than the test provides");
    }
}
