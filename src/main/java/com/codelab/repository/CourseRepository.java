package com.codelab.repository;

import com.codelab.domain.Course;
import com.codelab.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long> {

    Optional<Course> findByJoinCode(String joinCode);

    boolean existsByJoinCode(String joinCode);

    List<Course> findByLecturerOrderByCreatedAtDesc(User lecturer);

    List<Course> findAllByOrderByCreatedAtDesc();
}
