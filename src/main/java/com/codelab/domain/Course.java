package com.codelab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.time.Instant;
import java.util.Objects;

/**
 * A course a lecturer teaches, e.g. "CSC 201 - Computer Programming I, 2026/2027".
 *
 * <p>Students join with the course's {@code joinCode}, which the lecturer shares in class or on
 * the class WhatsApp group. {@code @ManyToOne} means many courses can belong to one lecturer.
 */
@Entity
public class Course {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(name = "academic_session", nullable = false, length = 20)
    private String academicSession;

    @Column(name = "join_code", nullable = false, unique = true, length = 12)
    private String joinCode;

    @ManyToOne(optional = false)
    @JoinColumn(name = "lecturer_id")
    private User lecturer;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Course() {
    }

    public Course(String code, String title, String academicSession, String joinCode, User lecturer, Instant createdAt) {
        this.code = Objects.requireNonNull(code).strip().toUpperCase();
        this.title = Objects.requireNonNull(title).strip();
        this.academicSession = Objects.requireNonNull(academicSession).strip();
        this.joinCode = Objects.requireNonNull(joinCode);
        this.lecturer = Objects.requireNonNull(lecturer);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getTitle() {
        return title;
    }

    public String getAcademicSession() {
        return academicSession;
    }

    public String getJoinCode() {
        return joinCode;
    }

    public User getLecturer() {
        return lecturer;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setJoinCode(String joinCode) {
        this.joinCode = Objects.requireNonNull(joinCode);
    }

    /** "CSC 201 - Computer Programming I" */
    public String getDisplayName() {
        return code + " - " + title;
    }

    public boolean isTaughtBy(Long userId) {
        return lecturer.getId().equals(userId);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Course course && id != null && id.equals(course.id));
    }

    @Override
    public int hashCode() {
        return Course.class.hashCode();
    }
}
