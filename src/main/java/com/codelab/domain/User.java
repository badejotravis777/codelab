package com.codelab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

/**
 * A person who can sign in: a student (username = matric number), a lecturer (staff ID) or an admin.
 *
 * <p>{@code @Entity} tells JPA (the Java Persistence API) that objects of this class are saved
 * as rows in a database table. Each field becomes a column. We never write SQL to save a user;
 * we call {@code userRepository.save(user)} and Hibernate writes the SQL for us.
 *
 * <p>Passwords are never stored. We store a <em>hash</em>: a one-way scramble of the password
 * (made with BCrypt). At login, the typed password is hashed again and the two hashes compared.
 */
@Entity
@Table(name = "app_user") // "user" is a reserved word in SQL databases.
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String username;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /** True for accounts created with a temporary password; the person must choose their own. */
    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** JPA needs a no-argument constructor to create objects when loading rows. */
    protected User() {
    }

    public User(String username, String fullName, String passwordHash, Role role, Instant createdAt) {
        this.username = normalizeUsername(username);
        this.fullName = Objects.requireNonNull(fullName).strip();
        this.passwordHash = Objects.requireNonNull(passwordHash);
        this.role = Objects.requireNonNull(role);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    /** "cu/23/csc/1001 " and "CU/23/CSC/1001" are the same person, so usernames are stored in capitals. */
    public static String normalizeUsername(String username) {
        return username.strip().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void changePassword(String newPasswordHash, boolean temporary) {
        this.passwordHash = Objects.requireNonNull(newPasswordHash);
        this.mustChangePassword = temporary;
    }

    /**
     * Two User objects are "equal" when they are the same database row. Entities compare by id,
     * not by their fields, because the fields (e.g. the name) can change.
     */
    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof User user && id != null && id.equals(user.id));
    }

    @Override
    public int hashCode() {
        return User.class.hashCode();
    }

    @Override
    public String toString() {
        return "User[" + username + ", " + role + "]";
    }
}
