package com.codelab.web;

import com.codelab.security.CurrentUser;
import com.codelab.service.CodeLabException;
import com.codelab.service.UserService;
import com.codelab.web.form.RegistrationForm;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Sign-in and student sign-up. (Checking the password itself is done by Spring Security.) */
@Controller
public class AuthController {

    private final UserService users;

    public AuthController(UserService users) {
        this.users = users;
    }

    @GetMapping("/login")
    public String login(@AuthenticationPrincipal CurrentUser me) {
        return me == null ? "auth/login" : "redirect:/";
    }

    @GetMapping("/register")
    public String registerForm(@AuthenticationPrincipal CurrentUser me, Model model) {
        if (me != null) {
            return "redirect:/";
        }
        model.addAttribute("form", new RegistrationForm());
        return "auth/register";
    }

    /**
     * {@code @Valid} checks the form's annotations; problems land in {@code errors}. If there are
     * any, we show the same page again with the messages. Otherwise we create the account and
     * <em>redirect</em>, so refreshing the next page does not submit the form a second time.
     */
    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegistrationForm form, BindingResult errors,
                           RedirectAttributes redirect) {
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            errors.rejectValue("confirmPassword", "mismatch", "The two passwords do not match");
        }
        if (errors.hasErrors()) {
            return "auth/register";
        }
        try {
            users.registerStudent(form.getMatricNumber(), form.getFullName(), form.getPassword(), form.getJoinCode());
        } catch (CodeLabException e) {
            errors.reject("registration", e.getMessage());
            return "auth/register";
        }
        Flash.success(redirect, "Your account is ready. Sign in with your matric number and password.");
        return "redirect:/login";
    }
}
