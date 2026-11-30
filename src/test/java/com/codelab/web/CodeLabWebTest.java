package com.codelab.web;

import com.codelab.domain.Assignment;
import com.codelab.domain.Course;
import com.codelab.domain.Role;
import com.codelab.domain.Submission;
import com.codelab.domain.User;
import com.codelab.grading.ComparisonMode;
import com.codelab.repository.SubmissionRepository;
import com.codelab.repository.UserRepository;
import com.codelab.security.CurrentUser;
import com.codelab.service.AssignmentDetails;
import com.codelab.service.AssignmentService;
import com.codelab.service.CourseService;
import com.codelab.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the whole application the way a browser uses it: real security, real database (in
 * memory), real grading. MockMvc sends requests straight into Spring without opening a network port.
 */
@SpringBootTest
@ActiveProfiles("test")
class CodeLabWebTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    private static final String CORRECT = """
            import java.util.Scanner;
            public class Main {
                public static void main(String[] args) {
                    Scanner in = new Scanner(System.in);
                    System.out.println(in.nextInt() + in.nextInt());
                }
            }
            """;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserService userService;
    @Autowired
    private CourseService courseService;
    @Autowired
    private AssignmentService assignmentService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private SubmissionRepository submissionRepository;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    // ----- helpers ---------------------------------------------------------------------------

    private CurrentUser newLecturer() {
        UserService.NewAccount account = userService.createStaff("LECT" + SEQUENCE.incrementAndGet(), "Dr. Test", Role.LECTURER);
        userService.changePassword(account.user().getId(), account.temporaryPassword(), "a-strong-password");
        return reload(account.user());
    }

    private CurrentUser newStudent(Course course) {
        User student = userService.registerStudent("TEST/" + SEQUENCE.incrementAndGet(), "Test Student", "student-pass", course.getJoinCode());
        return reload(student);
    }

    private CurrentUser reload(User user) {
        return new CurrentUser(userRepository.findById(user.getId()).orElseThrow());
    }

    private Assignment newAssignment(Course course, CurrentUser lecturer, Instant dueAt) {
        AssignmentDetails details = new AssignmentDetails("Add two numbers", "Print a + b.", "", dueAt,
                Duration.ofSeconds(2), ComparisonMode.IGNORE_TRAILING_SPACES, false, List.of(
                new AssignmentDetails.TestDetails("Sample", "2 3", "5", 4, false),
                new AssignmentDetails.TestDetails("Secret", "40 2", "42", 6, true)));
        Assignment assignment = assignmentService.create(course.getId(), details, lecturer);
        assignmentService.setPublished(assignment.getId(), true, lecturer);
        return assignment;
    }

    private Long submit(Assignment assignment, CurrentUser student, String code, boolean practice) throws Exception {
        MvcResult result = mvc.perform(post("/assignments/{id}/submissions", assignment.getId())
                        .param("source", code).param("practice", String.valueOf(practice))
                        .with(user(student)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/submissions/*"))
                .andReturn();
        String url = result.getResponse().getRedirectedUrl();
        return Long.valueOf(url.substring(url.lastIndexOf('/') + 1));
    }

    /** Grading happens on a background thread, so we wait (up to 30 s) for it to finish. */
    private Submission awaitGrading(Long submissionId) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            Submission submission = submissionRepository.findById(submissionId).orElseThrow();
            if (submission.getStatus().isFinished()) {
                return submission;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("Submission " + submissionId + " was not graded in time");
    }

    // ----- tests -----------------------------------------------------------------------------

    @Test
    void visitorsWhoAreNotSignedInAreSentToTheLoginPage() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/login")).andExpect(status().isOk());
    }

    @Test
    void studentRegistersWithAJoinCodeSubmitsAndIsGraded() throws Exception {
        CurrentUser lecturer = newLecturer();
        Course course = courseService.create(lecturer, "CSC 101", "Intro", "2026/2027");
        Assignment assignment = newAssignment(course, lecturer, Instant.now().plus(Duration.ofDays(1)));

        mvc.perform(post("/register").with(csrf())
                        .param("joinCode", course.getJoinCode().toLowerCase())
                        .param("matricNumber", "cu/26/csc/0042")
                        .param("fullName", "Ada Lovelace")
                        .param("password", "analytical-engine")
                        .param("confirmPassword", "analytical-engine"))
                .andExpect(redirectedUrl("/login"));
        CurrentUser student = reload(userRepository.findByUsername("CU/26/CSC/0042").orElseThrow());

        Long id = submit(assignment, student, CORRECT, false);
        Submission graded = awaitGrading(id);
        assertThat(graded.getScore()).isEqualTo(10);

        String page = mvc.perform(get("/submissions/{id}", id).with(user(student)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(page).contains("All tests passed").contains("10");

        String csv = mvc.perform(get("/assignments/{id}/grades.csv", assignment.getId()).with(user(lecturer)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(csv).contains("CU/26/CSC/0042,Ada Lovelace,10,10,100,2,2,Graded");
    }

    @Test
    void practiceRunsOnlyUseSampleTestsAndDoNotCount() throws Exception {
        CurrentUser lecturer = newLecturer();
        Course course = courseService.create(lecturer, "CSC 102", "Practice", "2026/2027");
        Assignment assignment = newAssignment(course, lecturer, Instant.now().plus(Duration.ofDays(1)));
        CurrentUser student = newStudent(course);

        Submission practice = awaitGrading(submit(assignment, student, CORRECT, true));

        assertThat(practice.isPractice()).isTrue();
        assertThat(practice.getTestsTotal()).isEqualTo(1);
        String csv = mvc.perform(get("/assignments/{id}/grades.csv", assignment.getId()).with(user(lecturer)))
                .andReturn().getResponse().getContentAsString();
        assertThat(csv).contains(student.getUsername() + ",Test Student,0,10,0,0,,Not submitted");
    }

    @Test
    void hiddenTestAnswersAreNeverShownToStudents() throws Exception {
        CurrentUser lecturer = newLecturer();
        Course course = courseService.create(lecturer, "CSC 103", "Hidden", "2026/2027");
        Assignment assignment = newAssignment(course, lecturer, Instant.now().plus(Duration.ofDays(1)));
        CurrentUser student = newStudent(course);
        String cheat = """
                public class Main {
                    public static void main(String[] args) { System.out.println(5); }
                }
                """;

        Long id = submit(assignment, student, cheat, false);
        awaitGrading(id);

        String studentView = mvc.perform(get("/submissions/{id}", id).with(user(student)))
                .andReturn().getResponse().getContentAsString();
        String lecturerView = mvc.perform(get("/submissions/{id}", id).with(user(lecturer)))
                .andReturn().getResponse().getContentAsString();
        assertThat(studentView).doesNotContain("40 2").doesNotContain("expected &quot;42&quot;");
        assertThat(lecturerView).contains("40 2").contains("42");
    }

    @Test
    void studentsOnlySeeTheirOwnCoursesAndNeverTheGradebook() throws Exception {
        CurrentUser lecturer = newLecturer();
        Course mine = courseService.create(lecturer, "CSC 104", "Mine", "2026/2027");
        Course other = courseService.create(lecturer, "CSC 105", "Other", "2026/2027");
        Assignment assignment = newAssignment(mine, lecturer, Instant.now().plus(Duration.ofDays(1)));
        CurrentUser student = newStudent(mine);

        mvc.perform(get("/courses/{id}", mine.getId()).with(user(student))).andExpect(status().isOk());
        mvc.perform(get("/courses/{id}", other.getId()).with(user(student))).andExpect(status().isForbidden());
        mvc.perform(get("/assignments/{id}/gradebook", assignment.getId()).with(user(student))).andExpect(status().isForbidden());
        mvc.perform(get("/assignments/{id}/similarity", assignment.getId()).with(user(student))).andExpect(status().isForbidden());
        mvc.perform(get("/admin").with(user(student))).andExpect(status().isForbidden());
    }

    @Test
    void submissionsAfterTheDeadlineAreRefusedButTheCodeIsKept() throws Exception {
        CurrentUser lecturer = newLecturer();
        Course course = courseService.create(lecturer, "CSC 106", "Late", "2026/2027");
        Assignment assignment = newAssignment(course, lecturer, Instant.now().minus(Duration.ofHours(1)));
        CurrentUser student = newStudent(course);

        mvc.perform(post("/assignments/{id}/submissions", assignment.getId())
                        .param("source", CORRECT).param("practice", "false").with(user(student)).with(csrf()))
                .andExpect(redirectedUrl("/assignments/" + assignment.getId()))
                .andExpect(flash().attribute("draft", CORRECT))
                .andExpect(flash().attributeExists("flashError"));
    }

    @Test
    void formsWithoutTheCsrfTokenAreRejected() throws Exception {
        CurrentUser lecturer = newLecturer();
        Course course = courseService.create(lecturer, "CSC 107", "Csrf", "2026/2027");
        CurrentUser student = newStudent(course);

        mvc.perform(post("/courses/join").param("joinCode", course.getJoinCode()).with(user(student)))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffWithATemporaryPasswordMustChooseANewOneFirst() throws Exception {
        UserService.NewAccount account = userService.createStaff("TEMP" + SEQUENCE.incrementAndGet(), "New Lecturer", Role.LECTURER);
        CurrentUser fresh = reload(account.user());

        mvc.perform(get("/").with(user(fresh))).andExpect(redirectedUrl("/account/password"));
        mvc.perform(get("/account/password").with(user(fresh))).andExpect(status().isOk());
    }
}
