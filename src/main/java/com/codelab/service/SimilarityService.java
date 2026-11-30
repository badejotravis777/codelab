package com.codelab.service;

import com.codelab.domain.Assignment;
import com.codelab.domain.Submission;
import com.codelab.repository.AssignmentRepository;
import com.codelab.repository.SubmissionRepository;
import com.codelab.security.CurrentUser;
import com.codelab.similarity.Match;
import com.codelab.similarity.MatchDetail;
import com.codelab.similarity.SimilarityDetector;
import com.codelab.similarity.SimilarityReport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Connects the copy detector to the database: it compares each student's latest submission
 * for an assignment and turns submission ids back into students.
 */
@Service
@Transactional(readOnly = true)
public class SimilarityService {

    /** Pairs below this score are not listed; they are almost always coincidence. */
    public static final double LIST_THRESHOLD = 0.3;

    public record Pair(Match match, Submission first, Submission second) {
    }

    public record Overview(Assignment assignment, int compared, List<Pair> pairs, List<List<Submission>> identicalGroups) {
    }

    /** One line of code for the side-by-side view; {@code block} is 0 when the line is not shared. */
    public record CodeLine(int number, String text, int block) {
    }

    public record Comparison(Assignment assignment, Submission first, Submission second, MatchDetail detail,
                             List<CodeLine> firstLines, List<CodeLine> secondLines) {
    }

    private final AssignmentRepository assignments;
    private final SubmissionRepository submissions;
    private final SimilarityDetector detector;
    private final AccessPolicy access;

    public SimilarityService(AssignmentRepository assignments, SubmissionRepository submissions,
                             SimilarityDetector detector, AccessPolicy access) {
        this.assignments = assignments;
        this.submissions = submissions;
        this.detector = detector;
        this.access = access;
    }

    public Overview overview(Long assignmentId, CurrentUser me) {
        Analysis analysis = analyze(assignmentId, me);
        List<Pair> pairs = analysis.report().matchesAtLeast(LIST_THRESHOLD).stream()
                .map(match -> new Pair(match, analysis.byId().get(match.first()), analysis.byId().get(match.second())))
                .toList();
        List<List<Submission>> groups = analysis.report().identicalGroups().stream()
                .map(group -> group.stream().map(analysis.byId()::get).toList())
                .toList();
        return new Overview(analysis.assignment(), analysis.byId().size(), pairs, groups);
    }

    public Comparison compare(Long assignmentId, Long firstId, Long secondId, CurrentUser me) {
        Analysis analysis = analyze(assignmentId, me);
        Submission first = analysis.byId().get(String.valueOf(firstId));
        Submission second = analysis.byId().get(String.valueOf(secondId));
        if (first == null || second == null) {
            throw new NotFoundException("Submission");
        }
        MatchDetail detail = analysis.report().detail(first.getId().toString(), second.getId().toString())
                .orElseThrow(() -> new NotFoundException("Comparison"));
        return new Comparison(analysis.assignment(), first, second, detail,
                lines(first.getSourceCode(), detail, true), lines(second.getSourceCode(), detail, false));
    }

    private record Analysis(Assignment assignment, Map<String, Submission> byId, SimilarityReport report) {
    }

    private Analysis analyze(Long assignmentId, CurrentUser me) {
        Assignment assignment = assignments.findWithTestsById(assignmentId).orElseThrow(() -> new NotFoundException("Assignment"));
        access.requireManage(assignment.getCourse(), me);
        List<Submission> latest = Submissions.latestPerStudent(
                submissions.findByAssignmentAndPracticeFalseOrderBySubmittedAtDesc(assignment));
        Map<String, Submission> byId = new LinkedHashMap<>();
        List<SimilarityDetector.Source> sources = new ArrayList<>();
        for (Submission submission : latest) {
            byId.put(submission.getId().toString(), submission);
            sources.add(new SimilarityDetector.Source(submission.getId().toString(), submission.getSourceCode()));
        }
        return new Analysis(assignment, byId, detector.analyze(sources, assignment.getStarterCode()));
    }

    private static List<CodeLine> lines(String source, MatchDetail detail, boolean first) {
        String[] lines = source.split("\n", -1);
        List<CodeLine> out = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            int number = i + 1;
            int block = first ? detail.blockForFirstLine(number) : detail.blockForSecondLine(number);
            out.add(new CodeLine(number, lines[i], block));
        }
        return out;
    }
}
