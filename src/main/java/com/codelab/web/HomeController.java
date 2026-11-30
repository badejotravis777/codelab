package com.codelab.web;

import com.codelab.security.CurrentUser;
import com.codelab.service.CourseService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The dashboard. A controller method handles one URL: it asks services for data, puts it in the
 * {@link Model}, and returns the name of the template that draws the page
 * ("dashboard" means src/main/resources/templates/dashboard.html).
 */
@Controller
public class HomeController {

    private final CourseService courses;

    public HomeController(CourseService courses) {
        this.courses = courses;
    }

    @GetMapping("/")
    public String dashboard(@AuthenticationPrincipal CurrentUser me, Model model) {
        model.addAttribute("courses", courses.dashboard(me));
        return "dashboard";
    }
}
