package com.codelab.service;

import com.codelab.domain.Assignment;
import com.codelab.domain.Submission;
import com.codelab.domain.User;
import com.codelab.repository.AssignmentRepository;
import com.codelab.repository.EnrollmentRepository;
import com.codelab.repository.SubmissionRepository;
import com.codelab.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The lecturer's view of a whole class for one assignment, and the grade export. */
@Service
@Transactional(readOnly = true)
public class GradebookService {

    /** One student's line in the gradebook. {@code latest} is null if they have not submitted. */
    public record Row(User student, Submission latest, int attempts) {
        public boolean submitted() {
            return latest != null;
        }
    }

    /** A bar of the score chart, e.g. "70-100%: 12 students". */
    public record Band(String label, int count, int percentOfClass) {
    }

    public record Gradebook(Assignment assignment, List<Row> rows, int submitted, int averagePercent, List<Band> bands) {
        public int notSubmitted() {
            return rows.size() - submitted;
        }
    }

    private static final int[] BAND_FLOORS = {70, 60, 50, 40, 0};
    private static final String[] BAND_LABELS = {"70-100%", "60-69%", "50-59%", "40-49%", "0-39%"};

    private final AssignmentRepository assignments;
    private final EnrollmentRepository enrollments;
    private final SubmissionRepository submissions;
    private final AccessPolicy access;

    public GradebookService(AssignmentRepository assignments, EnrollmentRepository enrollments,
                            SubmissionRepository submissions, AccessPolicy access) {
        this.assignments = assignments;
        this.enrollments = enrollments;
        this.submissions = submissions;
        this.access = access;
    }

    public Gradebook gradebook(Long assignmentId, CurrentUser me) {
        Assignment assignment = assignments.findWithTestsById(assignmentId)
                .orElseThrow(() -> new NotFoundException("Assignment"));
        access.requireManage(assignment.getCourse(), me);

        List<Submission> all = submissions.findByAssignmentAndPracticeFalseOrderBySubmittedAtDesc(assignment);
        Map<Long, Integer> attempts = new HashMap<>();
        for (Submission submission : all) {
            attempts.merge(submission.getStudent().getId(), 1, Integer::sum);
        }
        Map<Long, Submission> latest = new HashMap<>();
        for (Submission submission : Submissions.latestPerStudent(all)) {
            latest.put(submission.getStudent().getId(), submission);
        }

        List<Row> rows = enrollments.findStudentsOf(assignment.getCourse()).stream()
                .map(student -> new Row(student, latest.get(student.getId()), attempts.getOrDefault(student.getId(), 0)))
                .toList();

        List<Row> submitted = rows.stream().filter(Row::submitted).toList();
        int average = (int) Math.round(submitted.stream().mapToInt(row -> row.latest().getPercent()).average().orElse(0));
        int[] counts = new int[BAND_FLOORS.length];
        for (Row row : submitted) {
            int percent = row.latest().getPercent();
            for (int i = 0; i < BAND_FLOORS.length; i++) {
                if (percent >= BAND_FLOORS[i]) {
                    counts[i]++;
                    break;
                }
            }
        }
        List<Band> bands = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) {
            bands.add(new Band(BAND_LABELS[i], counts[i], submitted.isEmpty() ? 0 : Math.round(100f * counts[i] / submitted.size())));
        }
        return new Gradebook(assignment, rows, submitted.size(), average, bands);
    }

    /**
     * The grades as CSV, which opens in Excel and can be pasted into the school portal.
     * Every enrolled student gets a line; those who did not submit score 0.
     */
    public String csv(Long assignmentId, CurrentUser me, ZoneId zone) {
        Gradebook gradebook = gradebook(assignmentId, me);
        DateTimeFormatter time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(zone);
        StringBuilder out = new StringBuilder();
        out.append("matric_number,full_name,score,max_score,percent,tests_passed,tests_total,status,submitted_at,late\r\n");
        int maxScore = gradebook.assignment().getMaxScore();
        for (Row row : gradebook.rows()) {
            Submission s = row.latest();
            Csv.line(out,
                    row.student().getUsername(),
                    row.student().getFullName(),
                    s == null ? "0" : String.valueOf(s.getScore()),
                    String.valueOf(s == null ? maxScore : s.getMaxScore()),
                    s == null ? "0" : String.valueOf(s.getPercent()),
                    s == null ? "0" : String.valueOf(s.getTestsPassed()),
                    s == null ? "" : String.valueOf(s.getTestsTotal()),
                    s == null ? "Not submitted" : s.getStatus().label(),
                    s == null ? "" : time.format(s.getSubmittedAt()),
                    s != null && s.isLate() ? "yes" : "no");
        }
        return out.toString();
    }
}
