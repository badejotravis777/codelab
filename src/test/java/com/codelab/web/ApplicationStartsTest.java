package com.codelab.web;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** The simplest useful test: the whole application starts, and the database matches the entities. */
@SpringBootTest
@ActiveProfiles("test")
class ApplicationStartsTest {

    @Test
    void applicationStarts() {
    }
}
