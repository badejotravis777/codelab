package com.codelab.web;

import com.codelab.security.CurrentUser;
import com.codelab.service.CodeLabException;
import com.codelab.service.UserService;
import com.codelab.web.form.PasswordForm;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class AccountController {

    private final UserService users;

    public AccountController(UserService users) {
        this.users = users;
    }

    @GetMapping("/account/password")
    public String passwordForm(Model model) {
        model.addAttribute("form", new PasswordForm());
        return "account/password";
    }

    /** After a password change we sign the person out, so they sign in again with the new one. */
    @PostMapping("/account/password")
    public String changePassword(@Valid @ModelAttribute("form") PasswordForm form, BindingResult errors,
                                 @AuthenticationPrincipal CurrentUser me, Authentication authentication,
                                 HttpServletRequest request, HttpServletResponse response) {
        if (!form.getNewPassword().equals(form.getConfirmPassword())) {
            errors.rejectValue("confirmPassword", "mismatch", "The two passwords do not match");
        }
        if (errors.hasErrors()) {
            return "account/password";
        }
        try {
            users.changePassword(me.id(), form.getCurrentPassword(), form.getNewPassword());
        } catch (CodeLabException e) {
            errors.reject("password", e.getMessage());
            return "account/password";
        }
        new SecurityContextLogoutHandler().logout(request, response, authentication);
        return "redirect:/login?passwordChanged";
    }
}
