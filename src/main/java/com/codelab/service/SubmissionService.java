package com.codelab.service;

import com.codelab.config.CodeLabProperties;
import com.codelab.domain.Assignment;
import com.codelab.domain.Course;
import com.codelab.domain.Submission;
import com.codelab.domain.User;
import com.codelab.repository.AssignmentRepository;
import com.codelab.repository.SubmissionRepository;
import com.codelab.repository.UserRepository;
import com.codelab.security.CurrentUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Accepting code from students (and lecturers testing their own assignments) and showing results.
 */
@Service
@Transactional
public class SubmissionService {

    private final SubmissionRepository submissions;
    private final AssignmentRepository assignments;
    private final UserRepository users;
    private final AccessPolicy access;
    private final ApplicationEventPublisher events;
    private final CodeLabProperties properties;
    private final Clock clock;

    public SubmissionService(SubmissionRepository submissions, AssignmentRepository assignments, UserRepository users,
                             AccessPolicy access, ApplicationEventPublisher events, CodeLabProperties properties, Clock clock) {
        this.submissions = submissions;
        this.assignments = assignments;
        this.users = users;
        this.access = access;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Saves code and queues it for grading.
     *
     * @param practice true for "Run sample tests": not graded, and only the sample tests run for students.
     *                 Lecturers can only practise, and their practice runs use every test, so they can
     *                 check their own tests with a model answer before publishing.
     */
    public Submission submit(Long assignmentId, CurrentUser me, String sourceCode, boolean practice) {
        return submit(assignmentId, me, sourceCode, practice, true);
    }

    /**
     * The same, but lets {@link DemoData} skip the cooldown when it creates the example class:
     * it submits for many students within a second. Package-private, so web requests cannot use it.
     */
    Submission submit(Long assignmentId, CurrentUser me, String sourceCode, boolean practice, boolean enforceCooldown) {
        Assignment assignment = assignments.findWithTestsById(assignmentId)
                .orElseThrow(() -> new NotFoundException("Assignment"));
        access.requireView(assignment, me);
        boolean manager = access.canManage(assignment.getCourse(), me);
        if (!manager && !access.isEnrolled(assignment.getCourse(), me)) {
            throw new CodeLabException("Only students in this course can submit.");
        }
        if (manager) {
            practice = true;
        }

        String source = sourceCode == null ? "" : sourceCode.replace("\r\n", "\n");
        if (source.isBlank()) {
            throw new CodeLabException("There is no code to submit yet.");
        }
        int maxBytes = properties.grading().maxSourceKb() * 1024;
        if (source.getBytes(StandardCharsets.UTF_8).length > maxBytes) {
            throw new CodeLabException("Your code is larger than the " + properties.grading().maxSourceKb() + " KB limit.");
        }
        if (assignment.getTests().isEmpty()) {
            throw new CodeLabException("This assignment has no tests yet.");
        }

        User student = users.getReferenceById(me.id());
        Instant now = Instant.now(clock);
        if (enforceCooldown) {
            enforceCooldown(student, now);
        }

        boolean afterDeadline = !assignment.isOpen(now);
        if (!practice && afterDeadline && !assignment.isAllowLate()) {
            throw new CodeLabException("The deadline for this assignment has passed, so new submissions are closed. "
                    + "You can still use \"Run sample tests\" to practise.");
        }
        boolean samplesOnly = practice && !manager;
        Submission submission = submissions.save(
                new Submission(assignment, student, source, practice, samplesOnly, !practice && afterDeadline, now));
        events.publishEvent(new SubmissionQueuedEvent(submission.getId()));
        return submission;
    }

    /** Stops one person from flooding the grading queue by clicking Submit over and over. */
    private void enforceCooldown(User student, Instant now) {
        Duration cooldown = properties.grading().submissionCooldown();
        if (cooldown.isZero()) {
            return;
        }
        submissions.findFirstByStudentOrderBySubmittedAtDesc(student).ifPresent(last -> {
            Duration since = Duration.between(last.getSubmittedAt(), now);
            if (since.compareTo(cooldown) < 0) {
                long wait = cooldown.minus(since).toSeconds() + 1;
                throw new CodeLabException("Please wait " + wait + " more second" + (wait == 1 ? "" : "s")
                        + " before submitting again.");
            }
        });
    }

    /** One submission with its test results, if this person may see it. */
    @Transactional(readOnly = true)
    public Submission get(Long submissionId, CurrentUser me) {
        Submission submission = submissions.findWithResultsById(submissionId)
                .orElseThrow(() -> new NotFoundException("Submission"));
        access.requireView(submission, me);
        return submission;
    }

    /** This person's own submissions and practice runs for an assignment, newest first. */
    @Transactional(readOnly = true)
    public List<Submission> history(Assignment assignment, CurrentUser me) {
        return submissions.findByAssignmentAndStudentOrderBySubmittedAtDesc(assignment, users.getReferenceById(me.id()));
    }

    /** A student's latest real submission for each assignment of a course, keyed by assignment id. */
    @Transactional(readOnly = true)
    public Map<Long, Submission> latestByAssignment(Course course, CurrentUser me) {
        Map<Long, Submission> latest = new HashMap<>();
        for (Submission submission : submissions.findByStudentAndAssignmentCourseAndPracticeFalseOrderBySubmittedAtDesc(
                users.getReferenceById(me.id()), course)) {
            latest.putIfAbsent(submission.getAssignment().getId(), submission);
        }
        return latest;
    }

    /** The code to show in the editor: the newest attempt, or the starter code if there is none. */
    @Transactional(readOnly = true)
    public String codeToEdit(Assignment assignment, CurrentUser me) {
        Optional<Submission> latest = history(assignment, me).stream().findFirst();
        return latest.map(Submission::getSourceCode).orElse(assignment.getStarterCode());
    }

    /** Re-grades every student's latest submission, e.g. after a lecturer fixes a wrong test. */
    public int regradeLatest(Long assignmentId, CurrentUser me) {
        Assignment assignment = assignments.findWithTestsById(assignmentId).orElseThrow(() -> new NotFoundException("Assignment"));
        access.requireManage(assignment.getCourse(), me);
        List<Submission> latest = Submissions.latestPerStudent(
                submissions.findByAssignmentAndPracticeFalseOrderBySubmittedAtDesc(assignment));
        for (Submission submission : latest) {
            submission.requeue();
            events.publishEvent(new SubmissionQueuedEvent(submission.getId()));
        }
        return latest.size();
    }
}
