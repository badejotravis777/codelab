package com.codelab.web;

import com.codelab.domain.Role;
import com.codelab.service.CodeLabException;
import com.codelab.service.UserService;
import com.codelab.web.form.StaffForm;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.Serializable;

/** Administration. SecurityConfig only lets admins reach /admin/**. */
@Controller
public class AdminController {

    /** Shown once after creating an account or resetting a password. Kept as plain text in the session. */
    public record IssuedPassword(String username, String fullName, String password) implements Serializable {
        static IssuedPassword of(UserService.NewAccount account) {
            return new IssuedPassword(account.user().getUsername(), account.user().getFullName(), account.temporaryPassword());
        }
    }

    private final UserService users;

    public AdminController(UserService users) {
        this.users = users;
    }

    @GetMapping("/admin")
    public String index(Model model) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new StaffForm());
        }
        model.addAttribute("staff", users.staff());
        model.addAttribute("roles", new Role[]{Role.LECTURER, Role.ADMIN});
        return "admin/index";
    }

    @PostMapping("/admin/staff")
    public String createStaff(@Valid @ModelAttribute("form") StaffForm form, BindingResult errors,
                              Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                UserService.NewAccount account = users.createStaff(form.getUsername(), form.getFullName(), form.getRole());
                redirect.addFlashAttribute("issued", IssuedPassword.of(account));
                return "redirect:/admin";
            } catch (CodeLabException e) {
                errors.reject("staff", e.getMessage());
            }
        }
        model.addAttribute("staff", users.staff());
        model.addAttribute("roles", new Role[]{Role.LECTURER, Role.ADMIN});
        return "admin/index";
    }

    @PostMapping("/admin/reset-password")
    public String resetPassword(@RequestParam String username, RedirectAttributes redirect) {
        try {
            redirect.addFlashAttribute("issued", IssuedPassword.of(users.resetPassword(username)));
        } catch (CodeLabException e) {
            Flash.error(redirect, e.getMessage());
        }
        return "redirect:/admin";
    }
}
