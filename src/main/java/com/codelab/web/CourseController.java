package com.codelab.web;

import com.codelab.domain.Assignment;
import com.codelab.domain.Course;
import com.codelab.security.CurrentUser;
import com.codelab.service.AccessPolicy;
import com.codelab.service.AssignmentService;
import com.codelab.service.CodeLabException;
import com.codelab.service.CourseService;
import com.codelab.service.SubmissionService;
import com.codelab.web.form.CourseForm;
import jakarta.validation.Valid;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;

@Controller
public class CourseController {

    private final CourseService courses;
    private final AssignmentService assignments;
    private final SubmissionService submissions;
    private final AccessPolicy access;

    public CourseController(CourseService courses, AssignmentService assignments, SubmissionService submissions,
                            AccessPolicy access) {
        this.courses = courses;
        this.assignments = assignments;
        this.submissions = submissions;
        this.access = access;
    }

    @GetMapping("/courses/new")
    public String newCourse(@AuthenticationPrincipal CurrentUser me, Model model) {
        requireStaff(me);
        CourseForm form = new CourseForm();
        int year = LocalDate.now().getMonthValue() >= 9 ? LocalDate.now().getYear() : LocalDate.now().getYear() - 1;
        form.setAcademicSession(year + "/" + (year + 1));
        model.addAttribute("form", form);
        return "courses/new";
    }

    @PostMapping("/courses")
    public String create(@Valid @ModelAttribute("form") CourseForm form, BindingResult errors,
                         @AuthenticationPrincipal CurrentUser me, RedirectAttributes redirect) {
        requireStaff(me);
        if (errors.hasErrors()) {
            return "courses/new";
        }
        Course course = courses.create(me, form.getCode(), form.getTitle(), form.getAcademicSession());
        Flash.success(redirect, "Course created. Share the join code " + course.getJoinCode() + " with your students.");
        return "redirect:/courses/" + course.getId();
    }

    @PostMapping("/courses/join")
    public String join(@RequestParam String joinCode, @AuthenticationPrincipal CurrentUser me, RedirectAttributes redirect) {
        try {
            Course course = courses.join(me, joinCode);
            Flash.success(redirect, "You joined " + course.getDisplayName() + ".");
            return "redirect:/courses/" + course.getId();
        } catch (CodeLabException e) {
            Flash.error(redirect, e.getMessage());
            return "redirect:/";
        }
    }

    @GetMapping("/courses/{id}")
    public String show(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me, Model model) {
        Course course = courses.get(id, me);
        List<Assignment> list = assignments.forCourse(course, me);
        boolean manage = access.canManage(course, me);
        model.addAttribute("course", course);
        model.addAttribute("assignments", list);
        model.addAttribute("manage", manage);
        if (manage) {
            model.addAttribute("studentCount", courses.students(id, me).size());
        } else {
            model.addAttribute("latest", submissions.latestByAssignment(course, me));
        }
        return "courses/show";
    }

    @PostMapping("/courses/{id}/join-code")
    public String newJoinCode(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me, RedirectAttributes redirect) {
        Course course = courses.newJoinCode(id, me);
        Flash.success(redirect, "New join code: " + course.getJoinCode() + ". The old code no longer works.");
        return "redirect:/courses/" + id;
    }

    @GetMapping("/courses/{id}/students")
    public String students(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me, Model model) {
        model.addAttribute("course", courses.get(id, me));
        model.addAttribute("students", courses.students(id, me));
        return "courses/students";
    }

    private static void requireStaff(CurrentUser me) {
        if (!me.isStaff()) {
            throw new AccessDeniedException("Only lecturers can create courses");
        }
    }
}
