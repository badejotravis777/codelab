package com.codelab.similarity;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SimilarityDetectorTest {

    /** An honest solution to "print the grade for a score" (Nigerian 5-point scale). */
    private static final String ORIGINAL = """
            import java.util.Scanner;

            public class Main {
                public static void main(String[] args) {
                    Scanner input = new Scanner(System.in);
                    int score = input.nextInt();
                    String grade;
                    if (score >= 70) {
                        grade = "A";
                    } else if (score >= 60) {
                        grade = "B";
                    } else if (score >= 50) {
                        grade = "C";
                    } else if (score >= 45) {
                        grade = "D";
                    } else if (score >= 40) {
                        grade = "E";
                    } else {
                        grade = "F";
                    }
                    System.out.println("Grade: " + grade);
                }
            }
            """;

    /** The same program "disguised": renamed, re-spaced, comments added, messages changed. */
    private static final String DISGUISED_COPY = """
            import java.util.Scanner;
            // My own work, honestly
            public class GradeCalc
            {
                public static void main(String[] a)
                {
                    Scanner sc = new Scanner(System.in);
                    int mark = sc.nextInt();   // read the mark
                    String g;
                    if (mark >= 70) { g = "A"; }
                    else if (mark >= 60) { g = "B"; }
                    else if (mark >= 50) { g = "C"; }
                    else if (mark >= 45) { g = "D"; }
                    else if (mark >= 40) { g = "E"; }
                    else { g = "F"; }
                    System.out.println("Your grade is " + g);
                }
            }
            """;

    /** A genuinely different solution to the same problem. */
    private static final String DIFFERENT = """
            import java.util.Scanner;

            class Solution {
                static String gradeFor(int s) {
                    String[] bands = {"A", "B", "C", "D", "E"};
                    int[] cutoffs = {70, 60, 50, 45, 40};
                    for (int i = 0; i < cutoffs.length; i++) {
                        if (s >= cutoffs[i]) return bands[i];
                    }
                    return "F";
                }

                public static void main(String[] args) {
                    int s = new Scanner(System.in).nextInt();
                    System.out.println("Grade: " + gradeFor(s));
                }
            }
            """;

    private final SimilarityDetector detector = SimilarityDetector.withDefaults();

    private static Match between(SimilarityReport report, String a, String b) {
        return report.matches().stream()
                .filter(m -> (m.first().equals(a) && m.second().equals(b)) || (m.first().equals(b) && m.second().equals(a)))
                .findFirst()
                .orElse(new Match(a, b, 0, 0));
    }

    @Test
    void seesThroughRenamingReformattingAndComments() {
        SimilarityReport report = detector.analyze(List.of(
                new SimilarityDetector.Source("ada", ORIGINAL),
                new SimilarityDetector.Source("bola", DISGUISED_COPY),
                new SimilarityDetector.Source("chidi", DIFFERENT)), null);

        Match copied = between(report, "ada", "bola");
        assertThat(copied.percent()).isEqualTo(100);
        assertThat(copied.level()).isEqualTo(Match.Level.HIGH);
        assertThat(report.matches().get(0)).isEqualTo(copied);
        assertThat(report.identicalGroups()).containsExactly(List.of("ada", "bola"));
    }

    @Test
    void differentSolutionsScoreLow() {
        SimilarityReport report = detector.analyze(List.of(
                new SimilarityDetector.Source("ada", ORIGINAL),
                new SimilarityDetector.Source("chidi", DIFFERENT)), null);

        assertThat(between(report, "ada", "chidi").score()).isLessThan(0.4);
        assertThat(report.identicalGroups()).isEmpty();
    }

    @Test
    void ignoresStarterCodeHandedOutByTheLecturer() {
        String starter = """
                import java.util.Scanner;

                public class Main {
                    // Helper given by the lecturer: reads n numbers into an array.
                    static int[] readNumbers(Scanner in, int n) {
                        int[] numbers = new int[n];
                        for (int i = 0; i < n; i++) {
                            numbers[i] = in.nextInt();
                        }
                        return numbers;
                    }

                    public static void main(String[] args) {
                        Scanner in = new Scanner(System.in);
                        int[] numbers = readNumbers(in, in.nextInt());
                        // TODO: your code here
                    }
                }
                """;
        String studentOne = starter.replace("// TODO: your code here", """
                int total = 0;
                for (int x : numbers) total += x;
                System.out.println(total);
                """);
        String studentTwo = starter.replace("// TODO: your code here", """
                int best = numbers[0];
                int i = 1;
                while (i < numbers.length) {
                    if (numbers[i] > best) {
                        best = numbers[i];
                    }
                    i++;
                }
                System.out.println("Largest: " + best);
                """);
        List<SimilarityDetector.Source> sources = List.of(
                new SimilarityDetector.Source("one", studentOne),
                new SimilarityDetector.Source("two", studentTwo));

        double withoutStarter = between(detector.analyze(sources, null), "one", "two").score();
        double withStarter = between(detector.analyze(sources, starter), "one", "two").score();

        assertThat(withoutStarter).isGreaterThan(0.5);
        assertThat(withStarter).isLessThan(0.25).isLessThan(withoutStarter / 3);
    }

    @Test
    void ignoresCodeThatMostOfTheClassShares() {
        String boilerplate = """
                static int[] readAll(java.util.Scanner in) {
                    int n = in.nextInt();
                    int[] values = new int[n];
                    for (int i = 0; i < n; i++) {
                        values[i] = in.nextInt();
                    }
                    return values;
                }
                """;
        List<String> bodies = List.of(
                "int t = 0; for (int v : xs) { t += v; } System.out.println(t);",
                "int i = 0; int t = 0; while (i < xs.length) { t = t + xs[i]; i++; } System.out.println(t);",
                "if (xs.length == 0) { System.out.println(0); return; } int m = xs[0]; for (int v : xs) if (v > m) m = v; System.out.println(m);",
                "java.util.Arrays.sort(xs); System.out.println(xs[xs.length / 2]);",
                "long p = 1; int j = xs.length - 1; do { p *= xs[j]; j--; } while (j >= 0); System.out.println(p);",
                "String out = \"\"; for (int q = xs.length - 1; q >= 0; q--) out += xs[q] + \" \"; System.out.println(out.trim());");
        List<SimilarityDetector.Source> sources = new ArrayList<>();
        for (int i = 0; i < bodies.size(); i++) {
            sources.add(new SimilarityDetector.Source("s" + i, "class Main {\n" + boilerplate
                    + "public static void main(String[] args) {\nint[] xs = readAll(new java.util.Scanner(System.in));\n"
                    + bodies.get(i) + "\n}\n}\n"));
        }

        double unfiltered = new SimilarityDetector(12, 6, 1.0, 30).analyze(sources, null).matches().get(0).score();
        List<Match> filtered = detector.analyze(sources, null).matches();

        assertThat(unfiltered).isGreaterThan(0.5);
        assertThat(filtered).allSatisfy(match -> assertThat(match.score()).isLessThan(0.4));
    }

    @Test
    void detailNumbersTheSharedRegionsWithLineNumbers() {
        SimilarityReport report = detector.analyze(List.of(
                new SimilarityDetector.Source("ada", ORIGINAL),
                new SimilarityDetector.Source("bola", DISGUISED_COPY)), null);

        MatchDetail detail = report.detail("ada", "bola").orElseThrow();

        assertThat(detail.blocks()).isNotEmpty();
        MatchDetail.Block biggest = detail.blocks().get(0);
        assertThat(biggest.number()).isEqualTo(1);
        assertThat(biggest.firstStart()).isLessThanOrEqualTo(5);
        assertThat(biggest.secondEnd()).isGreaterThanOrEqualTo(15);
        assertThat(detail.blockForFirstLine(10)).isEqualTo(1);
        assertThat(report.detail("ada", "nobody")).isEmpty();
    }

    @Test
    void shortCoincidencesAreNotReported() {
        // Both students happen to write the same main signature with "throws", nothing more.
        String one = """
                import java.io.*;
                public class Main {
                    public static void main(String[] args) throws IOException {
                        BufferedReader r = new BufferedReader(new InputStreamReader(System.in));
                        System.out.println(r.readLine().length());
                    }
                }
                """;
        String two = """
                import java.util.Scanner;
                public class Main {
                    public static void main(String[] args) throws Exception {
                        int total = 0;
                        Scanner in = new Scanner(System.in);
                        while (in.hasNextInt()) {
                            total += in.nextInt();
                        }
                        System.out.println(total);
                    }
                }
                """;
        SimilarityReport report = detector.analyze(List.of(
                new SimilarityDetector.Source("one", one), new SimilarityDetector.Source("two", two)), null);

        assertThat(report.matches()).isEmpty();
    }

    @Test
    void neighbouringCoincidencesDoNotAddUpToAMatch() {
        // Found while testing the demo class: the shared imports and the shared main signature sit
        // next to each other in the first program but far apart in the second. Each is short, so
        // neither is evidence of copying, and together they must not count as one long match.
        String first = """
                import java.io.File;
                import java.util.Scanner;

                public class Main {
                    public static void main(String[] args) throws Exception {
                        Scanner answers = new Scanner(new File("/tmp/answers.txt"));
                        System.out.println(answers.nextLine());
                    }
                }
                """;
        String second = """
                import java.io.BufferedReader;
                import java.io.IOException;
                import java.io.InputStreamReader;

                public class Main {
                    private static String letter(int score) {
                        if (score < 40) return "F";
                        if (score < 70) return "B";
                        return "A";
                    }

                    public static void main(String[] args) throws IOException {
                        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
                        System.out.println("Grade: " + letter(Integer.parseInt(reader.readLine())));
                    }
                }
                """;
        SimilarityReport report = detector.analyze(List.of(
                new SimilarityDetector.Source("first", first), new SimilarityDetector.Source("second", second)), null);

        assertThat(report.matches()).isEmpty();
        assertThat(report.detail("first", "second").orElseThrow().blocks()).isEmpty();
    }

    @Test
    void tinyProgramsDoNotBreakAnything() {
        SimilarityReport report = detector.analyze(List.of(
                new SimilarityDetector.Source("a", "class A {}"),
                new SimilarityDetector.Source("b", ""),
                new SimilarityDetector.Source("c", "class A {}")), null);

        assertThat(report.matches()).isEmpty();
        assertThat(report.identicalGroups()).containsExactly(List.of("a", "c"));
    }
}
