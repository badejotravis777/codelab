package com.codelab.repository;

import com.codelab.domain.Assignment;
import com.codelab.domain.Course;
import com.codelab.domain.Submission;
import com.codelab.domain.SubmissionStatus;
import com.codelab.domain.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    List<Submission> findByAssignmentAndStudentOrderBySubmittedAtDesc(Assignment assignment, User student);

    /** Every real (non-practice) submission for an assignment, newest first. */
    List<Submission> findByAssignmentAndPracticeFalseOrderBySubmittedAtDesc(Assignment assignment);

    List<Submission> findByStatusInOrderBySubmittedAtAsc(Collection<SubmissionStatus> statuses);

    Optional<Submission> findFirstByStudentOrderBySubmittedAtDesc(User student);

    /** A student's real submissions across a whole course, newest first ("assignment.course" in the name). */
    List<Submission> findByStudentAndAssignmentCourseAndPracticeFalseOrderBySubmittedAtDesc(User student, Course course);

    /**
     * Loads a submission with its results, assignment, course and student in one go, ready for
     * the results page. LOAD means "these, plus whatever is normally loaded anyway".
     */
    @EntityGraph(type = EntityGraph.EntityGraphType.LOAD,
            attributePaths = {"results", "assignment", "assignment.course", "student"})
    Optional<Submission> findWithResultsById(Long id);
}
