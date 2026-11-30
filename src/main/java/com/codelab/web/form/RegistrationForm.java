package com.codelab.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * What a student types on the sign-up page.
 *
 * <p>The annotations are validation rules. When the form is submitted, Spring checks them and
 * collects any problems in a {@code BindingResult}, which the page then shows next to each field.
 * Spring fills the fields using the setters, so this class follows the "JavaBean" pattern:
 * private fields, a no-argument constructor, and getters and setters.
 */
public class RegistrationForm {

    @NotBlank(message = "Enter your matric number")
    @Size(max = 64)
    @Pattern(regexp = "[A-Za-z0-9/._\\- ]*", message = "Use only letters, numbers and / . _ -")
    private String matricNumber = "";

    @NotBlank(message = "Enter your full name")
    @Size(max = 120)
    private String fullName = "";

    @Size(min = 8, max = 72, message = "Use 8 to 72 characters")
    private String password = "";

    private String confirmPassword = "";

    @NotBlank(message = "Enter the join code from your lecturer")
    @Size(max = 12)
    private String joinCode = "";

    public String getMatricNumber() {
        return matricNumber;
    }

    public void setMatricNumber(String matricNumber) {
        this.matricNumber = matricNumber;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }

    public String getJoinCode() {
        return joinCode;
    }

    public void setJoinCode(String joinCode) {
        this.joinCode = joinCode;
    }
}
