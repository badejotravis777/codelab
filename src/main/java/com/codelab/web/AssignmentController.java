package com.codelab.web;

import com.codelab.domain.Assignment;
import com.codelab.domain.Course;
import com.codelab.grading.ComparisonMode;
import com.codelab.security.CurrentUser;
import com.codelab.service.AccessPolicy;
import com.codelab.service.AssignmentService;
import com.codelab.service.CodeLabException;
import com.codelab.service.CourseService;
import com.codelab.service.SubmissionService;
import com.codelab.web.form.AssignmentForm;
import com.codelab.web.form.TestCaseForm;
import jakarta.validation.Valid;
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

@Controller
public class AssignmentController {

    private final AssignmentService assignments;
    private final CourseService courses;
    private final SubmissionService submissions;
    private final AccessPolicy access;
    private final Dates dates;

    public AssignmentController(AssignmentService assignments, CourseService courses, SubmissionService submissions,
                                AccessPolicy access, Dates dates) {
        this.assignments = assignments;
        this.courses = courses;
        this.submissions = submissions;
        this.access = access;
        this.dates = dates;
    }

    /** The options for the "How to compare output" drop-down, available to every page of this controller. */
    @ModelAttribute("comparisonModes")
    public ComparisonMode[] comparisonModes() {
        return ComparisonMode.values();
    }

    @GetMapping("/courses/{courseId}/assignments/new")
    public String newAssignment(@PathVariable Long courseId, @AuthenticationPrincipal CurrentUser me, Model model) {
        Course course = courses.get(courseId, me);
        access.requireManage(course, me);
        model.addAttribute("course", course);
        model.addAttribute("form", AssignmentForm.blank(dates.zone()));
        return "assignments/form";
    }

    @PostMapping("/courses/{courseId}/assignments")
    public String create(@PathVariable Long courseId, @Valid @ModelAttribute("form") AssignmentForm form,
                         BindingResult errors, @RequestParam(required = false) String addTest,
                         @AuthenticationPrincipal CurrentUser me, Model model, RedirectAttributes redirect) {
        Course course = courses.get(courseId, me);
        access.requireManage(course, me);
        model.addAttribute("course", course);
        if (addTest != null) {
            form.getTests().add(new TestCaseForm("Test " + (form.getTests().size() + 1), "", "", 1, true));
            return "assignments/form";
        }
        if (errors.hasErrors()) {
            return "assignments/form";
        }
        try {
            Assignment assignment = assignments.create(courseId, form.toDetails(dates.zone()), me);
            Flash.success(redirect, "Assignment saved as a draft. Try it with a model answer below, then publish it.");
            return "redirect:/assignments/" + assignment.getId();
        } catch (CodeLabException e) {
            errors.reject("assignment", e.getMessage());
            return "assignments/form";
        }
    }

    /** Students see the editor; the lecturer sees the management page. */
    @GetMapping("/assignments/{id}")
    public String show(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me, Model model) {
        Assignment assignment = assignments.get(id, me);
        boolean manage = access.canManage(assignment.getCourse(), me);
        model.addAttribute("assignment", assignment);
        model.addAttribute("history", submissions.history(assignment, me));
        if (!model.containsAttribute("draft")) {
            model.addAttribute("draft", submissions.codeToEdit(assignment, me));
        }
        return manage ? "assignments/manage" : "assignments/work";
    }

    @GetMapping("/assignments/{id}/edit")
    public String edit(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me, Model model) {
        Assignment assignment = assignments.get(id, me);
        access.requireManage(assignment.getCourse(), me);
        model.addAttribute("course", assignment.getCourse());
        model.addAttribute("assignment", assignment);
        model.addAttribute("form", AssignmentForm.from(assignment, dates.zone()));
        return "assignments/form";
    }

    @PostMapping("/assignments/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") AssignmentForm form, BindingResult errors,
                         @RequestParam(required = false) String addTest, @AuthenticationPrincipal CurrentUser me,
                         Model model, RedirectAttributes redirect) {
        Assignment assignment = assignments.get(id, me);
        access.requireManage(assignment.getCourse(), me);
        model.addAttribute("course", assignment.getCourse());
        model.addAttribute("assignment", assignment);
        if (addTest != null) {
            form.getTests().add(new TestCaseForm("Test " + (form.getTests().size() + 1), "", "", 1, true));
            return "assignments/form";
        }
        if (errors.hasErrors()) {
            return "assignments/form";
        }
        try {
            assignments.update(id, form.toDetails(dates.zone()), me);
        } catch (CodeLabException e) {
            errors.reject("assignment", e.getMessage());
            return "assignments/form";
        }
        Flash.success(redirect, "Changes saved. Existing grades are unchanged; use \"Re-grade\" if you changed the tests.");
        return "redirect:/assignments/" + id;
    }

    @PostMapping("/assignments/{id}/publish")
    public String publish(@PathVariable Long id, @RequestParam boolean published,
                          @AuthenticationPrincipal CurrentUser me, RedirectAttributes redirect) {
        try {
            assignments.setPublished(id, published, me);
            Flash.success(redirect, published ? "Published: students can see it now." : "Unpublished: students can no longer see it.");
        } catch (CodeLabException e) {
            Flash.error(redirect, e.getMessage());
        }
        return "redirect:/assignments/" + id;
    }

    @PostMapping("/assignments/{id}/regrade")
    public String regrade(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me, RedirectAttributes redirect) {
        int count = submissions.regradeLatest(id, me);
        Flash.success(redirect, count == 0 ? "There are no submissions to re-grade yet."
                : "Re-grading " + count + " submission" + (count == 1 ? "" : "s") + ". Results appear in the gradebook shortly.");
        return "redirect:/assignments/" + id + "/gradebook";
    }
}
