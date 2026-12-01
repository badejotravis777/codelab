package com.codelab.service;

import com.codelab.config.CodeLabProperties;
import com.codelab.domain.Assignment;
import com.codelab.domain.Course;
import com.codelab.domain.Enrollment;
import com.codelab.domain.Role;
import com.codelab.domain.User;
import com.codelab.repository.CourseRepository;
import com.codelab.repository.EnrollmentRepository;
import com.codelab.repository.UserRepository;
import com.codelab.security.CurrentUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Fills an empty database with a realistic example class, for demonstrations and for trying
 * CodeLab out. It only runs with the "demo" profile:
 * <pre>./mvnw spring-boot:run -Dspring-boot.run.profiles=demo</pre>
 *
 * <p>The class itself (assignments, students, their programs) is described in {@link DemoContent}.
 */
@Component
@Profile("demo")
@Order(2)
public class DemoData implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    static final String LECTURER = "LECT001";
    static final String LECTURER_PASSWORD = "lecturer-demo";
    static final String STUDENT_PASSWORD = "student-demo";

    private final UserRepository users;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final AssignmentService assignments;
    private final SubmissionService submissions;
    private final PasswordEncoder passwordEncoder;
    private final CodeLabProperties properties;
    private final Clock clock;

    public DemoData(UserRepository users, CourseRepository courses, EnrollmentRepository enrollments,
                    AssignmentService assignments, SubmissionService submissions, PasswordEncoder passwordEncoder,
                    CodeLabProperties properties, Clock clock) {
        this.users = users;
        this.courses = courses;
        this.enrollments = enrollments;
        this.assignments = assignments;
        this.submissions = submissions;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (courses.count() > 0) {
            return;
        }
        Instant now = Instant.now(clock);
        User lecturer = users.save(new User(LECTURER, DemoContent.LECTURER_NAME, passwordEncoder.encode(LECTURER_PASSWORD), Role.LECTURER, now));
        Course course = courses.save(new Course(DemoContent.COURSE_CODE, DemoContent.COURSE_TITLE, DemoContent.SESSION,
                "DEMO24", lecturer, now));

        List<User> students = new ArrayList<>();
        String studentHash = passwordEncoder.encode(STUDENT_PASSWORD);
        for (int i = 0; i < DemoContent.STUDENT_NAMES.size(); i++) {
            User student = users.save(new User(DemoContent.matric(i), DemoContent.STUDENT_NAMES.get(i), studentHash, Role.STUDENT, now));
            enrollments.save(new Enrollment(course, student, now));
            students.add(student);
        }

        CurrentUser teacher = new CurrentUser(lecturer);
        Assignment sum = assignments.create(course.getId(), DemoContent.sumOfTwoNumbers(now), teacher);
        assignments.setPublished(sum.getId(), true, teacher);
        Assignment grades = assignments.create(course.getId(), DemoContent.gradeCalculator(now), teacher);
        assignments.setPublished(grades.getId(), true, teacher);
        assignments.create(course.getId(), DemoContent.multiplicationTable(now), teacher); // left as a draft

        for (DemoContent.DemoSubmission s : DemoContent.sumSubmissions()) {
            submit(sum, students.get(s.student()), s.code());
        }
        for (DemoContent.DemoSubmission s : DemoContent.gradeSubmissions()) {
            submit(grades, students.get(s.student()), s.code());
        }

        log.warn("""

                ==================================================================
                  Demo data loaded. Open CodeLab in your browser and sign in as:
                    lecturer: {} / {}
                    student:  DEMO/24/CSC/001 / {}   (001 to 012)
                    admin:    {} / {}
                  Students can join with the code DEMO24.
                ==================================================================""",
                LECTURER, LECTURER_PASSWORD, STUDENT_PASSWORD, properties.admin().username(), properties.admin().password());
    }

    private void submit(Assignment assignment, User student, String code) {
        submissions.submit(assignment.getId(), new CurrentUser(student), code, false, false);
    }
}
