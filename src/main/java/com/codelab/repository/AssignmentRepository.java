package com.codelab.repository;

import com.codelab.domain.Assignment;
import com.codelab.domain.Course;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    List<Assignment> findByCourseOrderByDueAtAsc(Course course);

    List<Assignment> findByCourseAndPublishedTrueOrderByDueAtAsc(Course course);

    /**
     * Loads an assignment together with its tests in one query. Without the entity graph the
     * tests would be loaded "lazily" (only when first used), which fails once the database
     * transaction has ended, for example while a web page is being drawn. (With the default FETCH
     * type, anything not listed would become lazy too, so we use LOAD.)
     */
    @EntityGraph(type = EntityGraph.EntityGraphType.LOAD, attributePaths = {"tests", "course", "course.lecturer"})
    Optional<Assignment> findWithTestsById(Long id);
}
