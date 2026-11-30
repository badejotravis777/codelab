package com.codelab.service;

import com.codelab.config.CodeLabProperties;
import com.codelab.domain.Role;
import com.codelab.domain.User;
import com.codelab.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * Makes sure there is always a way in: on the very first start, it creates the administrator
 * account. An {@link ApplicationRunner} runs once, right after the application has started.
 */
@Component
@Order(1)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final CodeLabProperties properties;
    private final Clock clock;

    public AdminBootstrap(UserRepository users, PasswordEncoder passwordEncoder, CodeLabProperties properties, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRole(Role.ADMIN)) {
            if (properties.admin().resetPassword()) {
                resetAdminPassword();
            }
            return;
        }
        String username = properties.admin().username();
        String password = properties.admin().password();
        boolean generated = password == null || password.isBlank();
        if (generated) {
            password = Passwords.randomPassword();
        }
        User admin = new User(username, "Administrator", passwordEncoder.encode(password), Role.ADMIN, Instant.now(clock));
        admin.changePassword(admin.getPasswordHash(), generated);
        users.save(admin);
        if (generated) {
            log.warn("""

                    ==================================================================
                      Created the first administrator account.
                        username: {}
                        password: {}
                      Sign in and choose a new password. This message is shown once.
                    ==================================================================""", admin.getUsername(), password);
        } else {
            log.info("Created the first administrator account '{}'.", admin.getUsername());
        }
    }

    /**
     * The way back in for a forgotten admin password: start CodeLab once with
     * {@code codelab.admin.reset-password=true} (the server installer's --reset-admin-password does
     * this) and a new one-time password is written to the log.
     */
    private void resetAdminPassword() {
        User admin = users.findByUsername(User.normalizeUsername(properties.admin().username())).orElse(null);
        if (admin == null || admin.getRole() != Role.ADMIN) {
            log.warn("Could not reset the admin password: there is no administrator called '{}'.", properties.admin().username());
            return;
        }
        String password = Passwords.randomPassword();
        admin.changePassword(passwordEncoder.encode(password), true);
        users.save(admin);
        log.warn("""

                ==================================================================
                  Reset the administrator's password.
                    username: {}
                    password: {}
                  Sign in and choose a new password. This message is shown once.
                ==================================================================""", admin.getUsername(), password);
    }
}
