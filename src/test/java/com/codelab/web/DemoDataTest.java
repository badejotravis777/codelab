package com.codelab.web;

import com.codelab.repository.CourseRepository;
import com.codelab.repository.SubmissionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The demo class must load on a real server too, where students must wait between submissions.
 * Found by testing the server installer: the demo set-up broke the 10-second cooldown rule and
 * stopped CodeLab from starting.
 */
@SpringBootTest(properties = {
        "codelab.grading.submission-cooldown=10s",
        "spring.datasource.url=jdbc:h2:mem:codelab-demo-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"})
@ActiveProfiles("demo")
class DemoDataTest {

    @Autowired
    private CourseRepository courses;
    @Autowired
    private SubmissionRepository submissions;

    @Test
    void demoClassLoadsEvenWithASubmissionCooldown() {
        assertThat(courses.count()).isEqualTo(1);
        assertThat(submissions.count()).isEqualTo(12);
    }
}
