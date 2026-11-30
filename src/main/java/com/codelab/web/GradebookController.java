package com.codelab.web;

import com.codelab.security.CurrentUser;
import com.codelab.service.GradebookService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.nio.charset.StandardCharsets;

@Controller
public class GradebookController {

    private final GradebookService gradebooks;
    private final Dates dates;

    public GradebookController(GradebookService gradebooks, Dates dates) {
        this.gradebooks = gradebooks;
        this.dates = dates;
    }

    @GetMapping("/assignments/{id}/gradebook")
    public String gradebook(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me, Model model) {
        model.addAttribute("gradebook", gradebooks.gradebook(id, me));
        return "assignments/gradebook";
    }

    /** Sends the grades as a file download. The byte-order mark makes Excel read the file as UTF-8. */
    @GetMapping("/assignments/{id}/grades.csv")
    public ResponseEntity<byte[]> csv(@PathVariable Long id, @AuthenticationPrincipal CurrentUser me) {
        GradebookService.Gradebook gradebook = gradebooks.gradebook(id, me);
        String csv = "﻿" + gradebooks.csv(id, me, dates.zone());
        String name = (gradebook.assignment().getCourse().getCode() + " " + gradebook.assignment().getTitle())
                .replaceAll("[^A-Za-z0-9]+", "-").replaceAll("(^-|-$)", "") + "-grades.csv";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
