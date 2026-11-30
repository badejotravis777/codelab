package com.codelab.service;

import com.codelab.domain.Course;
import com.codelab.domain.Enrollment;
import com.codelab.domain.User;
import com.codelab.repository.AssignmentRepository;
import com.codelab.repository.CourseRepository;
import com.codelab.repository.EnrollmentRepository;
import com.codelab.repository.UserRepository;
import com.codelab.security.CurrentUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/** Creating courses, joining them, and listing them for the dashboard. */
@Service
@Transactional
public class CourseService {

    /** A course plus the numbers the dashboard shows next to it. */
    public record CourseSummary(Course course, long students, long assignments) {
    }

    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final AssignmentRepository assignments;
    private final UserRepository users;
    private final AccessPolicy access;
    private final Clock clock;

    public CourseService(CourseRepository courses, EnrollmentRepository enrollments, AssignmentRepository assignments,
                         UserRepository users, AccessPolicy access, Clock clock) {
        this.courses = courses;
        this.enrollments = enrollments;
        this.assignments = assignments;
        this.users = users;
        this.access = access;
        this.clock = clock;
    }

    public Course create(CurrentUser me, String code, String title, String academicSession) {
        if (!me.isStaff()) {
            throw new AccessDeniedException("Only lecturers can create courses");
        }
        User lecturer = users.getReferenceById(me.id());
        return courses.save(new Course(code, title, academicSession, uniqueJoinCode(), lecturer, Instant.now(clock)));
    }

    public Course join(CurrentUser me, String joinCode) {
        if (!me.isStudent()) {
            throw new CodeLabException("Only students join courses. Lecturers create them.");
        }
        Course course = courses.findByJoinCode(joinCode.strip().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new CodeLabException("That join code does not match any course. Check it with your lecturer."));
        User student = users.getReferenceById(me.id());
        if (enrollments.existsByCourseAndStudent(course, student)) {
            throw new CodeLabException("You have already joined " + course.getCode() + ".");
        }
        enrollments.save(new Enrollment(course, student, Instant.now(clock)));
        return course;
    }

    /** Gives a course a new join code, e.g. if the old one was shared too widely. */
    public Course newJoinCode(Long courseId, CurrentUser me) {
        Course course = get(courseId, me);
        access.requireManage(course, me);
        course.setJoinCode(uniqueJoinCode());
        return course;
    }

    @Transactional(readOnly = true)
    public Course get(Long courseId, CurrentUser me) {
        Course course = courses.findById(courseId).orElseThrow(() -> new NotFoundException("Course"));
        access.requireView(course, me);
        return course;
    }

    /** The dashboard: a lecturer's own courses, a student's joined courses, or every course for admins. */
    @Transactional(readOnly = true)
    public List<CourseSummary> dashboard(CurrentUser me) {
        User user = users.getReferenceById(me.id());
        List<Course> list = switch (me.role()) {
            case ADMIN -> courses.findAllByOrderByCreatedAtDesc();
            case LECTURER -> courses.findByLecturerOrderByCreatedAtDesc(user);
            case STUDENT -> enrollments.findCoursesOf(user);
        };
        return list.stream()
                .map(course -> new CourseSummary(course, enrollments.countByCourse(course),
                        me.isStudent()
                                ? assignments.findByCourseAndPublishedTrueOrderByDueAtAsc(course).size()
                                : assignments.findByCourseOrderByDueAtAsc(course).size()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<User> students(Long courseId, CurrentUser me) {
        Course course = get(courseId, me);
        access.requireManage(course, me);
        return enrollments.findStudentsOf(course);
    }

    private String uniqueJoinCode() {
        String code;
        do {
            code = Passwords.randomJoinCode();
        } while (courses.existsByJoinCode(code));
        return code;
    }
}
