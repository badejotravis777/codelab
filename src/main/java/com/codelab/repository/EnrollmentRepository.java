package com.codelab.repository;

import com.codelab.domain.Course;
import com.codelab.domain.Enrollment;
import com.codelab.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    boolean existsByCourseAndStudent(Course course, User student);

    long countByCourse(Course course);

    /**
     * When a method name would get too long, {@code @Query} lets us write the query ourselves in
     * JPQL: like SQL, but it talks about Java classes and fields instead of tables and columns.
     */
    @Query("select e.course from Enrollment e where e.student = :student order by e.joinedAt desc")
    List<Course> findCoursesOf(User student);

    @Query("select e.student from Enrollment e where e.course = :course order by e.student.username")
    List<User> findStudentsOf(Course course);
}
