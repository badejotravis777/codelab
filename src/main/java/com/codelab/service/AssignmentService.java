package com.codelab.service;

import com.codelab.domain.Assignment;
import com.codelab.domain.Course;
import com.codelab.domain.TestCase;
import com.codelab.repository.AssignmentRepository;
import com.codelab.repository.CourseRepository;
import com.codelab.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Creating, editing, publishing and listing assignments. */
@Service
@Transactional
public class AssignmentService {

    private static final Duration MIN_TIME_LIMIT = Duration.ofMillis(500);
    private static final Duration MAX_TIME_LIMIT = Duration.ofSeconds(10);

    private final AssignmentRepository assignments;
    private final CourseRepository courses;
    private final AccessPolicy access;
    private final Clock clock;

    public AssignmentService(AssignmentRepository assignments, CourseRepository courses, AccessPolicy access, Clock clock) {
        this.assignments = assignments;
        this.courses = courses;
        this.access = access;
        this.clock = clock;
    }

    public Assignment create(Long courseId, AssignmentDetails details, CurrentUser me) {
        Course course = courses.findById(courseId).orElseThrow(() -> new NotFoundException("Course"));
        access.requireManage(course, me);
        Assignment assignment = new Assignment(course, Instant.now(clock));
        apply(assignment, details);
        return assignments.save(assignment);
    }

    public Assignment update(Long assignmentId, AssignmentDetails details, CurrentUser me) {
        Assignment assignment = load(assignmentId);
        access.requireManage(assignment.getCourse(), me);
        apply(assignment, details);
        return assignment; // Changes to a loaded entity are saved automatically when the transaction ends.
    }

    public Assignment setPublished(Long assignmentId, boolean published, CurrentUser me) {
        Assignment assignment = load(assignmentId);
        access.requireManage(assignment.getCourse(), me);
        if (published && assignment.getTests().isEmpty()) {
            throw new CodeLabException("Add at least one test before publishing.");
        }
        assignment.setPublished(published);
        return assignment;
    }

    /** One assignment with its tests, if this person may see it. */
    @Transactional(readOnly = true)
    public Assignment get(Long assignmentId, CurrentUser me) {
        Assignment assignment = load(assignmentId);
        access.requireView(assignment, me);
        return assignment;
    }

    /** The assignments of a course; students only see published ones. */
    @Transactional(readOnly = true)
    public List<Assignment> forCourse(Course course, CurrentUser me) {
        access.requireView(course, me);
        return access.canManage(course, me)
                ? assignments.findByCourseOrderByDueAtAsc(course)
                : assignments.findByCourseAndPublishedTrueOrderByDueAtAsc(course);
    }

    private Assignment load(Long assignmentId) {
        return assignments.findWithTestsById(assignmentId).orElseThrow(() -> new NotFoundException("Assignment"));
    }

    private static void apply(Assignment assignment, AssignmentDetails details) {
        if (details.tests().isEmpty()) {
            throw new CodeLabException("Add at least one test, so CodeLab knows what a correct answer looks like.");
        }
        if (details.tests().size() > Assignment.MAX_TESTS) {
            throw new CodeLabException("An assignment can have at most " + Assignment.MAX_TESTS + " tests.");
        }
        if (details.timeLimit().compareTo(MIN_TIME_LIMIT) < 0 || details.timeLimit().compareTo(MAX_TIME_LIMIT) > 0) {
            throw new CodeLabException("The time limit must be between 0.5 and 10 seconds.");
        }
        if (details.tests().stream().mapToInt(AssignmentDetails.TestDetails::points).sum() == 0) {
            throw new CodeLabException("At least one test must be worth some points.");
        }
        assignment.update(details.title(), details.instructions(), details.starterCode(), details.dueAt(),
                details.timeLimit(), details.comparisonMode(), details.allowLate());
        assignment.replaceTests(details.tests().stream()
                .map(t -> new TestCase(t.name(), t.input(), t.expectedOutput(), t.points(), t.hidden()))
                .toList());
    }
}
