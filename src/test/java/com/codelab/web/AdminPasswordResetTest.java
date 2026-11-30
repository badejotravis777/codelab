package com.codelab.web;

import com.codelab.config.CodeLabProperties;
import com.codelab.domain.User;
import com.codelab.repository.UserRepository;
import com.codelab.service.AdminBootstrap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;

/** A forgotten admin password can be replaced by starting CodeLab with codelab.admin.reset-password=true. */
@SpringBootTest
@ActiveProfiles("test")
class AdminPasswordResetTest {

    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private Clock clock;
    @Autowired
    private CodeLabProperties properties;

    @Test
    void resetGivesTheAdminANewOneTimePassword() {
        User before = users.findByUsername("ADMIN").orElseThrow();
        assertThat(passwordEncoder.matches("admin-test-password", before.getPasswordHash())).isTrue();

        CodeLabProperties withReset = new CodeLabProperties(properties.institution(), properties.timeZone(),
                new CodeLabProperties.Admin("admin", "", true), properties.grading());
        new AdminBootstrap(users, passwordEncoder, withReset, clock).run(null);

        User after = users.findByUsername("ADMIN").orElseThrow();
        assertThat(passwordEncoder.matches("admin-test-password", after.getPasswordHash())).isFalse();
        assertThat(after.isMustChangePassword()).isTrue();
    }
}
