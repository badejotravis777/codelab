package com.codelab.service;

import com.codelab.domain.Submission;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Helpers for lists of submissions. */
final class Submissions {

    private Submissions() {
    }

    /**
     * Given submissions sorted newest first, keeps only each student's newest one.
     * {@code putIfAbsent} only stores the first submission seen per student, which is the newest.
     */
    static List<Submission> latestPerStudent(List<Submission> newestFirst) {
        Map<Long, Submission> latest = new LinkedHashMap<>();
        for (Submission submission : newestFirst) {
            latest.putIfAbsent(submission.getStudent().getId(), submission);
        }
        return new ArrayList<>(latest.values());
    }
}
