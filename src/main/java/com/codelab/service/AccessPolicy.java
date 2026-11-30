package com.codelab.service;

import com.codelab.domain.Assignment;
import com.codelab.domain.Course;
import com.codelab.domain.Submission;
import com.codelab.repository.EnrollmentRepository;
import com.codelab.repository.UserRepository;
import com.codelab.security.CurrentUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * Every "who may see or change this?" rule in one place.
 *
 * <ul>
 *   <li>A course is <b>managed</b> by its lecturer (and by admins).</li>
 *   <li>A course is <b>visible</b> to whoever manages it and to students enrolled in it.</li>
 *   <li>Students only see <b>published</b> assignments.</li>
 *   <li>A submission is visible to the student who made it and to whoever manages the course.</li>
 * </ul>
 *
 * Breaking a rule throws {@link AccessDeniedException}, which Spring Security turns into a 403 page.
 */
@Component
public class AccessPolicy {

    private final EnrollmentRepository enrollments;
    private final UserRepository users;

    public AccessPolicy(EnrollmentRepository enrollments, UserRepository users) {
        this.enrollments = enrollments;
        this.users = users;
    }

    public boolean canManage(Course course, CurrentUser me) {
        return me.isAdmin() || course.isTaughtBy(me.id());
    }

    public boolean isEnrolled(Course course, CurrentUser me) {
        return me.isStudent() && enrollments.existsByCourseAndStudent(course, users.getReferenceById(me.id()));
    }

    public void requireManage(Course course, CurrentUser me) {
        if (!canManage(course, me)) {
            throw new AccessDeniedException("Only the course lecturer can do this");
        }
    }

    public void requireView(Course course, CurrentUser me) {
        if (!canManage(course, me) && !isEnrolled(course, me)) {
            throw new AccessDeniedException("You are not part of this course");
        }
    }

    public void requireView(Assignment assignment, CurrentUser me) {
        requireView(assignment.getCourse(), me);
        if (!assignment.isPublished() && !canManage(assignment.getCourse(), me)) {
            throw new AccessDeniedException("This assignment is not published yet");
        }
    }

    public void requireView(Submission submission, CurrentUser me) {
        boolean own = submission.getStudent().getId().equals(me.id());
        if (!own && !canManage(submission.getAssignment().getCourse(), me)) {
            throw new AccessDeniedException("This is someone else's submission");
        }
    }
}
