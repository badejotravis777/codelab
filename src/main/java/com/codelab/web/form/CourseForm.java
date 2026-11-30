package com.codelab.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class CourseForm {

    @NotBlank(message = "Enter the course code, e.g. CSC 201")
    @Size(max = 20)
    private String code = "";

    @NotBlank(message = "Enter the course title")
    @Size(max = 150)
    private String title = "";

    @Pattern(regexp = "\\d{4}/\\d{4}", message = "Write the session like 2026/2027")
    private String academicSession = "";

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAcademicSession() {
        return academicSession;
    }

    public void setAcademicSession(String academicSession) {
        this.academicSession = academicSession;
    }
}
