package com.codelab.service;

import com.codelab.domain.Course;
import com.codelab.domain.Enrollment;
import com.codelab.domain.Role;
import com.codelab.domain.User;
import com.codelab.repository.CourseRepository;
import com.codelab.repository.EnrollmentRepository;
import com.codelab.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Creating accounts and changing passwords.
 *
 * <p>{@code @Transactional} means each public method runs inside one database transaction: either
 * everything it changes is saved, or (if an exception is thrown) nothing is. A student is never
 * left half-registered without their course enrollment.
 */
@Service
@Transactional
public class UserService {

    /** A new account and the one-time password to hand to its owner. */
    public record NewAccount(User user, String temporaryPassword) {
    }

    private final UserRepository users;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public UserService(UserRepository users, CourseRepository courses, EnrollmentRepository enrollments,
                       PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.courses = courses;
        this.enrollments = enrollments;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    /** A student signs up with their matric number and a course join code from their lecturer. */
    public User registerStudent(String matricNumber, String fullName, String password, String joinCode) {
        String username = User.normalizeUsername(matricNumber);
        Course course = courses.findByJoinCode(joinCode.strip().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new CodeLabException("That join code does not match any course. Check it with your lecturer."));
        if (users.existsByUsername(username)) {
            throw new CodeLabException("An account for " + username + " already exists. Sign in instead, or ask "
                    + "an administrator to reset your password.");
        }
        Passwords.check(password, username);
        Instant now = Instant.now(clock);
        User student = users.save(new User(username, fullName, passwordEncoder.encode(password), Role.STUDENT, now));
        enrollments.save(new Enrollment(course, student, now));
        return student;
    }

    /** An admin creates a lecturer or another admin. They choose their own password at first sign-in. */
    public NewAccount createStaff(String username, String fullName, Role role) {
        if (role == Role.STUDENT) {
            throw new IllegalArgumentException("Students register themselves");
        }
        String normalized = User.normalizeUsername(username);
        if (users.existsByUsername(normalized)) {
            throw new CodeLabException("The username " + normalized + " is already taken.");
        }
        String temporary = Passwords.randomPassword();
        User user = new User(normalized, fullName, passwordEncoder.encode(temporary), role, Instant.now(clock));
        user.changePassword(user.getPasswordHash(), true); // marks the password as temporary
        return new NewAccount(users.save(user), temporary);
    }

    /** An admin resets someone's forgotten password to a new temporary one. */
    public NewAccount resetPassword(String username) {
        User user = users.findByUsername(User.normalizeUsername(username))
                .orElseThrow(() -> new CodeLabException("There is no account called " + username + "."));
        String temporary = Passwords.randomPassword();
        user.changePassword(passwordEncoder.encode(temporary), true);
        return new NewAccount(user, temporary);
    }

    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("Account"));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new CodeLabException("Your current password is not correct.");
        }
        if (currentPassword.equals(newPassword)) {
            throw new CodeLabException("Please choose a password different from the current one.");
        }
        Passwords.check(newPassword, user.getUsername());
        user.changePassword(passwordEncoder.encode(newPassword), false);
    }

    @Transactional(readOnly = true)
    public List<User> staff() {
        List<User> staff = new ArrayList<>(users.findByRoleOrderByFullNameAsc(Role.LECTURER));
        staff.addAll(users.findByRoleOrderByFullNameAsc(Role.ADMIN));
        return staff;
    }
}
