package com.codelab.web.form;

import com.codelab.domain.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class StaffForm {

    @NotBlank(message = "Enter a username, e.g. the staff ID")
    @Size(max = 64)
    @Pattern(regexp = "[A-Za-z0-9/._\\-]*", message = "Use only letters, numbers and / . _ -")
    private String username = "";

    @NotBlank(message = "Enter the person's full name")
    @Size(max = 120)
    private String fullName = "";

    @NotNull
    private Role role = Role.LECTURER;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }
}
