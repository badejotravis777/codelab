package com.codelab.service;

import com.codelab.config.CodeLabProperties;
import com.codelab.domain.Assignment;
import com.codelab.domain.Course;
import com.codelab.domain.Enrollment;
import com.codelab.domain.Role;
import com.codelab.domain.User;
import com.codelab.grading.ComparisonMode;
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
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Fills an empty database with a realistic example class, for demonstrations and for trying
 * CodeLab out. It only runs with the "demo" profile:
 * <pre>./mvnw spring-boot:run -Dspring-boot.run.profiles=demo</pre>
 *
 * <p>Everything here is invented: the people, the course and the matric numbers.
 */
@Component
@Profile("demo")
@Order(2)
public class DemoData implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    static final String LECTURER = "LECT001";
    static final String LECTURER_PASSWORD = "lecturer-demo";
    static final String STUDENT_PASSWORD = "student-demo";

    private static final String[] STUDENT_NAMES = {
            "Adaeze Nwosu", "Bolaji Adeyemi", "Chidi Okeke", "Damilola Bakare", "Emeka Eze", "Funke Ogunleye",
            "Gbenga Afolabi", "Halima Bello", "Ifeoma Obi", "Jide Ojo", "Kemi Lawal", "Tobi Oladipo"};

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
        User lecturer = users.save(new User(LECTURER, "Dr. Ngozi Okafor", passwordEncoder.encode(LECTURER_PASSWORD), Role.LECTURER, now));
        Course course = courses.save(new Course("CSC 201", "Computer Programming I", "2026/2027", "DEMO24", lecturer, now));

        List<User> students = new ArrayList<>();
        String studentHash = passwordEncoder.encode(STUDENT_PASSWORD);
        for (int i = 0; i < STUDENT_NAMES.length; i++) {
            User student = users.save(new User(String.format("DEMO/24/CSC/%03d", i + 1), STUDENT_NAMES[i], studentHash, Role.STUDENT, now));
            enrollments.save(new Enrollment(course, student, now));
            students.add(student);
        }

        CurrentUser teacher = new CurrentUser(lecturer);
        Assignment sum = assignments.create(course.getId(), sumOfTwoNumbers(now), teacher);
        assignments.setPublished(sum.getId(), true, teacher);
        Assignment grades = assignments.create(course.getId(), gradeCalculator(now), teacher);
        assignments.setPublished(grades.getId(), true, teacher);
        assignments.create(course.getId(), multiplicationTable(now), teacher); // left as a draft

        submit(sum, students.get(0), SUM_CORRECT);
        submit(sum, students.get(1), SUM_CORRECT.replace("a + b", "b + a"));
        submit(sum, students.get(3), SUM_WRONG);

        String[] gradeSolutions = {GRADES_ADA, GRADES_BOLA_COPY, GRADES_CHIDI, GRADES_DAMI, GRADES_EMEKA_BUG,
                GRADES_FUNKE_TYPO, GRADES_GBENGA, GRADES_HALIMA_BLOCKED, GRADES_IFEOMA_PARTIAL_COPY};
        for (int i = 0; i < gradeSolutions.length; i++) {
            submit(grades, students.get(i), gradeSolutions[i]);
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

    private static AssignmentDetails sumOfTwoNumbers(Instant now) {
        return new AssignmentDetails(
                "Sum of two numbers",
                """
                        Read two whole numbers from the input and print their sum.

                        Input: two integers separated by a space, for example: 2 3
                        Output: one line containing the sum, for example: 5""",
                """
                        import java.util.Scanner;

                        public class Main {
                            public static void main(String[] args) {
                                Scanner in = new Scanner(System.in);
                                // Read two numbers and print their sum
                            }
                        }
                        """,
                now.plus(Duration.ofDays(3)), Duration.ofSeconds(2), ComparisonMode.IGNORE_TRAILING_SPACES, false,
                List.of(
                        new AssignmentDetails.TestDetails("Small numbers", "2 3\n", "5\n", 2, false),
                        new AssignmentDetails.TestDetails("Zero", "0 0\n", "0\n", 2, false),
                        new AssignmentDetails.TestDetails("Negative numbers", "-7 4\n", "-3\n", 3, true),
                        new AssignmentDetails.TestDetails("Large numbers", "1000000 2500000\n", "3500000\n", 3, true)));
    }

    private static AssignmentDetails gradeCalculator(Instant now) {
        return new AssignmentDetails(
                "Grade calculator",
                """
                        Read a score from 0 to 100 and print the letter grade on the 5-point scale:

                          70 - 100  A
                          60 - 69   B
                          50 - 59   C
                          45 - 49   D
                          40 - 44   E
                          0  - 39   F

                        Print it exactly like this:  Grade: B
                        Be careful with the boundaries: a score of exactly 70 is an A.""",
                """
                        import java.util.Scanner;

                        public class Main {
                            public static void main(String[] args) {
                                Scanner in = new Scanner(System.in);
                                int score = in.nextInt();
                                // Work out the grade and print it, e.g. "Grade: A"
                            }
                        }
                        """,
                now.plus(Duration.ofDays(7)), Duration.ofSeconds(2), ComparisonMode.IGNORE_TRAILING_SPACES, false,
                List.of(
                        new AssignmentDetails.TestDetails("A score of 75", "75\n", "Grade: A\n", 1, false),
                        new AssignmentDetails.TestDetails("A score of 39", "39\n", "Grade: F\n", 1, false),
                        new AssignmentDetails.TestDetails("Exactly 70", "70\n", "Grade: A\n", 2, true),
                        new AssignmentDetails.TestDetails("Exactly 69", "69\n", "Grade: B\n", 1, true),
                        new AssignmentDetails.TestDetails("Exactly 50", "50\n", "Grade: C\n", 1, true),
                        new AssignmentDetails.TestDetails("Exactly 45", "45\n", "Grade: D\n", 1, true),
                        new AssignmentDetails.TestDetails("Exactly 40", "40\n", "Grade: E\n", 1, true),
                        new AssignmentDetails.TestDetails("Zero", "0\n", "Grade: F\n", 1, true),
                        new AssignmentDetails.TestDetails("Perfect score", "100\n", "Grade: A\n", 1, true)));
    }

    private static AssignmentDetails multiplicationTable(Instant now) {
        return new AssignmentDetails(
                "Multiplication table",
                "Read a number n and print its multiplication table from 1 to 12, one line each, like: 3 x 4 = 12",
                "",
                now.plus(Duration.ofDays(14)), Duration.ofSeconds(2), ComparisonMode.IGNORE_TRAILING_SPACES, false,
                List.of(new AssignmentDetails.TestDetails("Table of 2", "2\n",
                        "2 x 1 = 2\n2 x 2 = 4\n2 x 3 = 6\n2 x 4 = 8\n2 x 5 = 10\n2 x 6 = 12\n"
                                + "2 x 7 = 14\n2 x 8 = 16\n2 x 9 = 18\n2 x 10 = 20\n2 x 11 = 22\n2 x 12 = 24\n", 5, false)));
    }

    // ----- Example student programs ---------------------------------------------------------

    private static final String SUM_CORRECT = """
            import java.util.Scanner;

            public class Main {
                public static void main(String[] args) {
                    Scanner in = new Scanner(System.in);
                    int a = in.nextInt();
                    int b = in.nextInt();
                    System.out.println(a + b);
                }
            }
            """;

    private static final String SUM_WRONG = """
            import java.util.Scanner;

            public class Main {
                public static void main(String[] args) {
                    Scanner in = new Scanner(System.in);
                    int a = in.nextInt();
                    int b = in.nextInt();
                    System.out.println("The sum is " + (a + b));
                }
            }
            """;

    private static final String GRADES_ADA = """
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

    /** Ada's program, renamed and re-spaced, with comments added. The copy detector should not be fooled. */
    private static final String GRADES_BOLA_COPY = """
            import java.util.Scanner;
            // Grade calculator - my own work
            public class Main
            {
                public static void main(String[] args)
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
                    System.out.println("Grade: " + g);
                }
            }
            """;

    private static final String GRADES_CHIDI = """
            import java.util.Scanner;

            class Main {
                static String gradeFor(int s) {
                    String[] letters = {"A", "B", "C", "D", "E"};
                    int[] cutoffs = {70, 60, 50, 45, 40};
                    for (int i = 0; i < cutoffs.length; i++) {
                        if (s >= cutoffs[i]) {
                            return letters[i];
                        }
                    }
                    return "F";
                }

                public static void main(String[] args) {
                    int s = new Scanner(System.in).nextInt();
                    System.out.println("Grade: " + gradeFor(s));
                }
            }
            """;

    private static final String GRADES_DAMI = """
            import java.util.Scanner;

            public class Main {
                public static void main(String[] args) {
                    int n = new Scanner(System.in).nextInt();
                    char letter = n >= 70 ? 'A' : n >= 60 ? 'B' : n >= 50 ? 'C' : n >= 45 ? 'D' : n >= 40 ? 'E' : 'F';
                    System.out.printf("Grade: %c%n", letter);
                }
            }
            """;

    /** Uses > instead of >=, so the boundary tests (exactly 70, 50, ...) fail. */
    private static final String GRADES_EMEKA_BUG = """
            import java.util.Scanner;

            public class Main {
                public static void main(String[] args) {
                    Scanner scanner = new Scanner(System.in);
                    int score = scanner.nextInt();
                    if (score > 70) {
                        System.out.println("Grade: A");
                    } else if (score > 60) {
                        System.out.println("Grade: B");
                    } else if (score > 50) {
                        System.out.println("Grade: C");
                    } else if (score > 45) {
                        System.out.println("Grade: D");
                    } else if (score > 40) {
                        System.out.println("Grade: E");
                    } else {
                        System.out.println("Grade: F");
                    }
                }
            }
            """;

    private static final String GRADES_FUNKE_TYPO = """
            import java.util.Scanner;

            public class Main {
                public static void main(String[] args) {
                    Scanner in = new Scanner(System.in);
                    int score = in.nextInt()
                    System.out.println("Grade: " + (score >= 70 ? "A" : "F"));
                }
            }
            """;

    private static final String GRADES_GBENGA = """
            import java.io.BufferedReader;
            import java.io.IOException;
            import java.io.InputStreamReader;

            public class Main {
                private static String letter(int score) {
                    if (score < 40) return "F";
                    if (score < 45) return "E";
                    if (score < 50) return "D";
                    if (score < 60) return "C";
                    if (score < 70) return "B";
                    return "A";
                }

                public static void main(String[] args) throws IOException {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
                    int score = Integer.parseInt(reader.readLine().trim());
                    System.out.println("Grade: " + letter(score));
                }
            }
            """;

    private static final String GRADES_HALIMA_BLOCKED = """
            import java.io.File;
            import java.util.Scanner;

            public class Main {
                public static void main(String[] args) throws Exception {
                    Scanner answers = new Scanner(new File("/tmp/answers.txt"));
                    System.out.println(answers.nextLine());
                }
            }
            """;

    /** Chidi's idea with the loop rewritten and names changed: partly copied. */
    private static final String GRADES_IFEOMA_PARTIAL_COPY = """
            import java.util.Scanner;

            class Main {
                static String gradeFor(int value) {
                    String[] grades = {"A", "B", "C", "D", "E"};
                    int[] limits = {70, 60, 50, 45, 40};
                    for (int k = 0; k < limits.length; k++) {
                        if (value >= limits[k]) {
                            return grades[k];
                        }
                    }
                    return "F";
                }

                public static void main(String[] args) {
                    Scanner keyboard = new Scanner(System.in);
                    int value = keyboard.nextInt();
                    String result = gradeFor(value);
                    System.out.println("Grade: " + result);
                }
            }
            """;
}
