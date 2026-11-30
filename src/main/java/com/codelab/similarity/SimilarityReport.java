package com.codelab.similarity;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The result of comparing a whole class: every pair with something in common, most similar first.
 */
public final class SimilarityReport {

    private final Map<String, Fingerprinter.Program> programs;
    private final Set<Long> ignored;
    private final Set<Long> starter;
    private final List<Match> matches;
    private final List<List<String>> identicalGroups;
    private final SimilarityDetector detector;

    SimilarityReport(Map<String, Fingerprinter.Program> programs, Set<Long> ignored, Set<Long> starter,
                     List<Match> matches, List<List<String>> identicalGroups, SimilarityDetector detector) {
        this.programs = programs;
        this.ignored = ignored;
        this.starter = starter;
        this.matches = List.copyOf(matches);
        this.identicalGroups = List.copyOf(identicalGroups);
        this.detector = detector;
    }

    /** Groups of two or more programs that are identical apart from names, literals and layout. */
    public List<List<String>> identicalGroups() {
        return identicalGroups;
    }

    public List<Match> matches() {
        return matches;
    }

    /** Only the pairs at or above a score, e.g. {@code matchesAtLeast(0.4)}. */
    public List<Match> matchesAtLeast(double score) {
        return matches.stream().filter(match -> match.score() >= score).toList();
    }

    public int programCount() {
        return programs.size();
    }

    /** The side-by-side detail for two programs, or empty if either id is unknown. */
    public Optional<MatchDetail> detail(String firstId, String secondId) {
        Fingerprinter.Program first = programs.get(firstId);
        Fingerprinter.Program second = programs.get(secondId);
        if (first == null || second == null || firstId.equals(secondId)) {
            return Optional.empty();
        }
        return Optional.of(detector.detail(first, second, ignored, starter));
    }
}
