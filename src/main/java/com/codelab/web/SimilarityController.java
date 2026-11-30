package com.codelab.web;

import com.codelab.security.CurrentUser;
import com.codelab.service.SimilarityService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class SimilarityController {

    private final SimilarityService similarity;

    public SimilarityController(SimilarityService similarity) {
        this.similarity = similarity;
    }

    @GetMapping("/assignments/{id}/similarity")
    public String overview(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me, Model model) {
        model.addAttribute("overview", similarity.overview(id, me));
        return "assignments/similarity";
    }

    @GetMapping("/assignments/{id}/similarity/compare")
    public String compare(@PathVariable Long id, @RequestParam Long first, @RequestParam Long second,
                          @AuthenticationPrincipal CurrentUser me, Model model) {
        model.addAttribute("comparison", similarity.compare(id, first, second, me));
        return "assignments/compare";
    }
}
