package com.codelab.repository;

import com.codelab.domain.Role;
import com.codelab.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Database access for users.
 *
 * <p>This is only an interface: Spring Data writes the implementation for us at start-up by
 * reading the method names. {@code findByUsername} becomes
 * {@code select * from app_user where username = ?}. {@link JpaRepository} adds the basics:
 * {@code save}, {@code findById}, {@code findAll}, {@code delete} and more.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByRole(Role role);

    List<User> findByRoleOrderByFullNameAsc(Role role);
}
