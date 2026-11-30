package com.codelab.security;

import com.codelab.domain.Role;
import com.codelab.domain.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * The signed-in person, as Spring Security sees them. One of these is stored in the session at
 * login, and controllers receive it with {@code @AuthenticationPrincipal CurrentUser me}.
 *
 * <p>It is a small snapshot (id, name, role) rather than the {@link User} entity itself, so the
 * session never holds a database object that could go stale.
 */
public final class CurrentUser implements UserDetails {

    private final Long id;
    private final String username;
    private final String fullName;
    private final Role role;
    private final String passwordHash;
    private final boolean mustChangePassword;

    public CurrentUser(User user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.fullName = user.getFullName();
        this.role = user.getRole();
        this.passwordHash = user.getPasswordHash();
        this.mustChangePassword = user.isMustChangePassword();
    }

    public Long id() {
        return id;
    }

    public String fullName() {
        return fullName;
    }

    public Role role() {
        return role;
    }

    public boolean isStudent() {
        return role == Role.STUDENT;
    }

    public boolean isLecturer() {
        return role == Role.LECTURER;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    /** Lecturers and admins can create courses and see grades. */
    public boolean isStaff() {
        return role == Role.LECTURER || role == Role.ADMIN;
    }

    public boolean mustChangePassword() {
        return mustChangePassword;
    }

    /** Spring Security checks roles such as {@code hasRole("ADMIN")} against these. */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
