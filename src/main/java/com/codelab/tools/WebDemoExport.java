package com.codelab.tools;

import com.codelab.grading.Grader;
import com.codelab.grading.GradingReport;
import com.codelab.grading.SandboxSettings;
import com.codelab.grading.TestSpec;
import com.codelab.service.AssignmentDetails;
import com.codelab.service.DemoContent;
import com.codelab.similarity.Match;
import com.codelab.similarity.MatchDetail;
import com.codelab.similarity.SimilarityDetector;
import com.codelab.similarity.SimilarityReport;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns the demo class ({@link DemoContent}) into {@code web-demo/src/data/demo.json} for the
 * website demo. The lecturer pages of that website show what this tool computes with CodeLab's
 * real engine: every example program is graded by the real {@link Grader}, and the class is
 * checked by the real {@link SimilarityDetector}.
 *
 * <p>Run it after changing the demo class (it needs a JDK, because it compiles the programs):
 * <pre>./mvnw -q compile && java -cp target/classes com.codelab.tools.WebDemoExport web-demo/src/data/demo.json</pre>
 */
public final class WebDemoExport {

    private WebDemoExport() {
    }

    public static void main(String[] args) throws IOException {
        Path output = Path.of(args.length > 0 ? args[0] : "web-demo/src/data/demo.json");
        Instant now = Instant.now();
        List<AssignmentDetails> assignments = List.of(
                DemoContent.sumOfTwoNumbers(now), DemoContent.gradeCalculator(now), DemoContent.multiplicationTable(now));
        AssignmentDetails showcase = assignments.get(1);

        Json json = new Json();
        json.open('{');
        json.field("generatedBy").string("CodeLab WebDemoExport (real grader and copy detector)");
        json.field("course").open('{')
                .field("code").string(DemoContent.COURSE_CODE)
                .field("title").string(DemoContent.COURSE_TITLE)
                .field("session").string(DemoContent.SESSION)
                .field("lecturer").string(DemoContent.LECTURER_NAME)
                .close('}');

        json.field("assignments").open('[');
        for (AssignmentDetails a : assignments) {
            json.item().open('{')
                    .field("id").string(slug(a.title()))
                    .field("title").string(a.title())
                    .field("instructions").string(a.instructions())
                    .field("starterCode").string(a.starterCode())
                    .field("timeLimitMs").number(a.timeLimit().toMillis())
                    .field("comparisonMode").string(a.comparisonMode().name())
                    .field("maxScore").number(a.tests().stream().mapToInt(AssignmentDetails.TestDetails::points).sum());
            json.field("tests").open('[');
            for (AssignmentDetails.TestDetails t : a.tests()) {
                json.item().open('{')
                        .field("name").string(t.name())
                        .field("input").string(t.input())
                        .field("expected").string(t.expectedOutput())
                        .field("points").number(t.points())
                        .field("hidden").bool(t.hidden())
                        .close('}');
            }
            json.close(']').close('}');
        }
        json.close(']');

        // ---- The lecturer showcase: the "Grade calculator" assignment, graded for real. ----
        List<TestSpec> specs = showcase.tests().stream()
                .map(t -> new TestSpec(t.name(), t.input(), t.expectedOutput(), t.points()))
                .toList();
        int maxScore = specs.stream().mapToInt(TestSpec::points).sum();
        Map<String, String> sources = new LinkedHashMap<>();
        Map<String, GradingReport> reports = new LinkedHashMap<>();
        try (Grader grader = new Grader(SandboxSettings.defaults())) {
            for (DemoContent.DemoSubmission s : DemoContent.gradeSubmissions()) {
                String matric = DemoContent.matric(s.student());
                sources.put(matric, s.code());
                reports.put(matric, grader.grade(s.code(), specs, showcase.timeLimit(), showcase.comparisonMode()));
                System.out.println("Graded " + matric + ": " + reports.get(matric).status()
                        + " " + reports.get(matric).score() + "/" + maxScore);
            }
        }

        json.field("showcase").open('{');
        json.field("assignmentId").string(slug(showcase.title()));
        json.field("students").open('[');
        for (int i = 0; i < DemoContent.STUDENT_NAMES.size(); i++) {
            String matric = DemoContent.matric(i);
            GradingReport report = reports.get(matric);
            json.item().open('{')
                    .field("matric").string(matric)
                    .field("name").string(DemoContent.STUDENT_NAMES.get(i))
                    .field("submitted").bool(report != null);
            if (report != null) {
                json.field("status").string(report.status().name())
                        .field("score").number(report.score())
                        .field("maxScore").number(maxScore)
                        .field("testsPassed").number(report.passedCount())
                        .field("testsTotal").number(specs.size())
                        .field("percent").number(Math.round(100.0 * report.score() / maxScore))
                        .field("message").string(report.message().lines().findFirst().orElse(""));
            }
            json.close('}');
        }
        json.close(']');

        List<SimilarityDetector.Source> similaritySources = new ArrayList<>();
        sources.forEach((matric, code) -> similaritySources.add(new SimilarityDetector.Source(matric, code)));
        SimilarityReport similarity = SimilarityDetector.withDefaults().analyze(similaritySources, showcase.starterCode());
        json.field("similarity").open('{');
        json.field("compared").number(sources.size());
        json.field("pairs").open('[');
        for (Match match : similarity.matchesAtLeast(0.3)) {
            MatchDetail detail = similarity.detail(match.first(), match.second()).orElseThrow();
            json.item().open('{')
                    .field("first").string(match.first())
                    .field("second").string(match.second())
                    .field("percent").number(match.percent())
                    .field("firstPercent").number(Math.round(match.firstShare() * 100))
                    .field("secondPercent").number(Math.round(match.secondShare() * 100))
                    .field("level").string(match.level().name());
            json.field("blocks").open('[');
            for (MatchDetail.Block b : detail.blocks()) {
                json.item().open('{')
                        .field("number").number(b.number())
                        .field("firstStart").number(b.firstStart()).field("firstEnd").number(b.firstEnd())
                        .field("secondStart").number(b.secondStart()).field("secondEnd").number(b.secondEnd())
                        .field("tokens").number(b.tokens())
                        .close('}');
            }
            json.close(']').close('}');
        }
        json.close(']');
        json.field("identical").open('[');
        for (List<String> group : similarity.identicalGroups()) {
            json.item().open('[');
            for (String matric : group) {
                json.item().string(matric);
            }
            json.close(']');
        }
        json.close(']').close('}');

        json.field("sources").open('{');
        sources.forEach((matric, code) -> json.field(matric).string(code));
        json.close('}');
        json.close('}').close('}');

        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.writeString(output, json.toString() + "\n", StandardCharsets.UTF_8);
        System.out.println("Wrote " + output);
    }

    /** "Grade calculator" becomes "grade-calculator". */
    static String slug(String title) {
        return title.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    /**
     * A tiny JSON writer, so this tool needs nothing but the JDK. It tracks whether a comma is
     * needed before the next value, and indents for readable diffs.
     */
    static final class Json {
        private final StringBuilder out = new StringBuilder();
        private final List<Boolean> first = new ArrayList<>();
        private boolean afterField;

        Json open(char bracket) {
            out.append(bracket);
            first.add(true);
            afterField = false;
            return this;
        }

        Json close(char bracket) {
            boolean empty = first.remove(first.size() - 1);
            if (!empty) {
                newline();
            }
            out.append(bracket);
            return this;
        }

        Json field(String name) {
            separator();
            appendString(name);
            out.append(": ");
            afterField = true;
            return this;
        }

        Json item() {
            separator();
            afterField = true;
            return this;
        }

        Json string(String value) {
            valueStart();
            appendString(value);
            return this;
        }

        Json number(long value) {
            valueStart();
            out.append(value);
            return this;
        }

        Json bool(boolean value) {
            valueStart();
            out.append(value);
            return this;
        }

        private void valueStart() {
            if (!afterField) {
                separator();
            }
            afterField = false;
        }

        private void separator() {
            int last = first.size() - 1;
            if (!first.get(last)) {
                out.append(',');
            }
            first.set(last, false);
            newline();
        }

        private void newline() {
            out.append('\n').append("  ".repeat(first.size()));
        }

        private void appendString(String text) {
            out.append('"');
            for (char c : text.toCharArray()) {
                switch (c) {
                    case '"' -> out.append("\\\"");
                    case '\\' -> out.append("\\\\");
                    case '\n' -> out.append("\\n");
                    case '\r' -> out.append("\\r");
                    case '\t' -> out.append("\\t");
                    default -> {
                        if (c < 0x20) {
                            out.append(String.format("\\u%04x", (int) c));
                        } else {
                            out.append(c);
                        }
                    }
                }
            }
            out.append('"');
        }

        @Override
        public String toString() {
            return out.toString();
        }
    }
}
