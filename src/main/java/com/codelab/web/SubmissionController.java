package com.codelab.web;

import com.codelab.domain.Submission;
import com.codelab.security.CurrentUser;
import com.codelab.service.AccessPolicy;
import com.codelab.service.CodeLabException;
import com.codelab.service.SubmissionService;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;

@Controller
public class SubmissionController {

    private final SubmissionService submissions;
    private final AccessPolicy access;

    public SubmissionController(SubmissionService submissions, AccessPolicy access) {
        this.submissions = submissions;
        this.access = access;
    }

    @PostMapping("/assignments/{id}/submissions")
    public String submit(@PathVariable Long id, @RequestParam(defaultValue = "") String source,
                         @RequestParam(defaultValue = "false") boolean practice,
                         @AuthenticationPrincipal CurrentUser me, RedirectAttributes redirect) {
        try {
            Submission submission = submissions.submit(id, me, source, practice);
            return "redirect:/submissions/" + submission.getId();
        } catch (CodeLabException e) {
            Flash.error(redirect, e.getMessage());
            redirect.addFlashAttribute("draft", source); // Never lose what the student typed.
            return "redirect:/assignments/" + id;
        }
    }

    @GetMapping("/submissions/{id}")
    public String show(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me, Model model) {
        Submission submission = submissions.get(id, me);
        model.addAttribute("submission", submission);
        model.addAttribute("manage", access.canManage(submission.getAssignment().getCourse(), me));
        return "submissions/show";
    }

    /**
     * A tiny JSON endpoint the results page asks every second or two while grading is in progress.
     * {@code @ResponseBody} means "send this object as the response" instead of drawing a template;
     * Spring turns the Map into JSON such as {"status":"RUNNING","finished":false}.
     */
    @GetMapping(value = "/submissions/{id}/status", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public Map<String, Object> status(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me) {
        Submission submission = submissions.get(id, me);
        return Map.of("status", submission.getStatus().name(), "finished", submission.getStatus().isFinished());
    }
}
