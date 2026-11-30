package com.codelab.similarity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Compares every pair of submissions for an assignment and ranks them by how much code they share.
 *
 * <p>It works in two stages, like a search engine:
 * <ol>
 *   <li><b>Find candidates fast.</b> Each program is reduced to a small winnowed sample of
 *       fingerprints. Pairs that share no fingerprint are skipped straight away.</li>
 *   <li><b>Measure exactly.</b> For the remaining pairs we mark every token of one program that
 *       sits inside a k-gram also found in the other, and report the fraction marked.</li>
 * </ol>
 *
 * <p>Two sources of innocent similarity are removed first:
 * <ul>
 *   <li><b>Starter code</b>: anything the lecturer handed out is ignored, and is not counted as
 *       part of the student's own code either.</li>
 *   <li><b>Common code</b>: fragments that appear in a large part of the class (such as
 *       {@code Scanner in = new Scanner(System.in);}) say nothing about copying and are ignored.
 *       Because this could hide a solution copied by most of the class, identical submissions are
 *       also reported separately ({@link SimilarityReport#identicalGroups()}).</li>
 * </ul>
 */
public final class SimilarityDetector {

    /** A program to compare: an id (we use the submission id) and its source code. */
    public record Source(String id, String code) {
    }

    private final Fingerprinter fingerprinter;
    private final double commonFraction;
    private final int minMatchTokens;

    /**
     * @param k              tokens per k-gram; smaller finds shorter matches but more coincidences
     * @param window         winnowing window
     * @param commonFraction fragments found in more than this fraction of programs are ignored
     * @param minMatchTokens shared runs shorter than this are treated as coincidence. Real copying
     *                       produces long runs; two students who both wrote
     *                       {@code public static void main(String[] args) throws IOException {}} do not.
     */
    public SimilarityDetector(int k, int window, double commonFraction, int minMatchTokens) {
        if (minMatchTokens < k) {
            throw new IllegalArgumentException("minMatchTokens must be at least k");
        }
        this.fingerprinter = new Fingerprinter(k, window);
        this.commonFraction = commonFraction;
        this.minMatchTokens = minMatchTokens;
    }

    /** Defaults that work well for short beginner programs. */
    public static SimilarityDetector withDefaults() {
        return new SimilarityDetector(12, 6, 0.5, 20);
    }

    public SimilarityReport analyze(List<Source> sources, String starterCode) {
        Map<String, Fingerprinter.Program> programs = new LinkedHashMap<>();
        for (Source source : sources) {
            programs.put(source.id(), fingerprinter.fingerprint(source.id(), source.code()));
        }

        Set<Long> starter = starterCode == null || starterCode.isBlank()
                ? Set.of()
                : fingerprinter.fingerprint("starter", starterCode).allHashes();
        Set<Long> ignored = new HashSet<>(starter);
        ignored.addAll(commonHashes(programs.values()));

        List<Fingerprinter.Program> list = new ArrayList<>(programs.values());
        List<Match> matches = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                Match match = compare(list.get(i), list.get(j), ignored, starter);
                if (match.score() > 0) {
                    matches.add(match);
                }
            }
        }
        matches.sort(Comparator.comparingDouble(Match::score).reversed());
        return new SimilarityReport(programs, ignored, starter, matches, identicalGroups(programs.values()), this);
    }

    /** k-gram hashes that appear in so many programs that they must be standard code, not copying. */
    private Set<Long> commonHashes(Iterable<Fingerprinter.Program> programs) {
        Map<Long, Integer> programsContaining = new HashMap<>();
        int count = 0;
        for (Fingerprinter.Program program : programs) {
            count++;
            for (long hash : program.allHashes()) {
                programsContaining.merge(hash, 1, Integer::sum);
            }
        }
        int limit = Math.max(3, (int) Math.ceil(count * commonFraction));
        Set<Long> common = new HashSet<>();
        programsContaining.forEach((hash, seenIn) -> {
            if (seenIn > limit) {
                common.add(hash);
            }
        });
        return common;
    }

    /**
     * Groups programs that are identical once names, literals, spacing and comments are ignored.
     * This catches a leaked solution copied by most of the class, which the "common code" filter
     * would otherwise hide.
     */
    private static List<List<String>> identicalGroups(Iterable<Fingerprinter.Program> programs) {
        Map<Long, List<String>> byShape = new LinkedHashMap<>();
        for (Fingerprinter.Program program : programs) {
            if (!program.tokens().isEmpty()) {
                byShape.computeIfAbsent(program.shapeHash(), shape -> new ArrayList<>()).add(program.id());
            }
        }
        List<List<String>> groups = new ArrayList<>();
        for (List<String> group : byShape.values()) {
            if (group.size() > 1) {
                groups.add(List.copyOf(group));
            }
        }
        groups.sort(Comparator.comparingInt((List<String> group) -> group.size()).reversed());
        return groups;
    }

    Match compare(Fingerprinter.Program a, Fingerprinter.Program b, Set<Long> ignored, Set<Long> starter) {
        if (!shareAFingerprint(a, b, ignored)) {
            return new Match(a.id(), b.id(), 0, 0); // Stage 1: no candidate, skip the exact measure.
        }
        return new Match(a.id(), b.id(), share(a, b, ignored, starter), share(b, a, ignored, starter));
    }

    private static boolean shareAFingerprint(Fingerprinter.Program a, Fingerprinter.Program b, Set<Long> ignored) {
        Set<Long> smaller = a.hashes().size() <= b.hashes().size() ? a.hashes() : b.hashes();
        Set<Long> larger = smaller == a.hashes() ? b.hashes() : a.hashes();
        for (long hash : smaller) {
            if (larger.contains(hash) && !ignored.contains(hash)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Stage 2: the fraction of {@code program}'s own tokens that sit inside a k-gram also found
     * in {@code other}. Tokens that came from the starter code count on neither side of the fraction.
     */
    private double share(Fingerprinter.Program program, Fingerprinter.Program other, Set<Long> ignored, Set<Long> starter) {
        int k = fingerprinter.k();
        int size = program.tokens().size();
        boolean[] shared = new boolean[size];
        boolean[] fromStarter = new boolean[size];
        long[] kGrams = program.kGrams();
        for (int start = 0; start < kGrams.length; start++) {
            long hash = kGrams[start];
            boolean[] mark = starter.contains(hash) ? fromStarter
                    : other.allHashes().contains(hash) && !ignored.contains(hash) ? shared : null;
            if (mark != null) {
                for (int i = start; i < start + k; i++) {
                    mark[i] = true;
                }
            }
        }
        dropShortRuns(shared);
        int ownTokens = 0;
        int sharedTokens = 0;
        for (int i = 0; i < size; i++) {
            if (!fromStarter[i]) {
                ownTokens++;
                if (shared[i]) {
                    sharedTokens++;
                }
            }
        }
        return ownTokens == 0 ? 0 : (double) sharedTokens / ownTokens;
    }

    /** Un-marks every run of consecutive shared tokens that is shorter than {@code minMatchTokens}. */
    private void dropShortRuns(boolean[] shared) {
        int i = 0;
        while (i < shared.length) {
            if (!shared[i]) {
                i++;
                continue;
            }
            int start = i;
            while (i < shared.length && shared[i]) {
                i++;
            }
            if (i - start < minMatchTokens) {
                for (int j = start; j < i; j++) {
                    shared[j] = false;
                }
            }
        }
    }

    /** Groups the shared k-grams of two programs into numbered regions for side-by-side display. */
    MatchDetail detail(Fingerprinter.Program a, Fingerprinter.Program b, Set<Long> ignored, Set<Long> starter) {
        Match match = compare(a, b, ignored, starter);
        int k = fingerprinter.k();

        // Where each k-gram hash occurs in b. A hash can occur several times (repeated else-if
        // branches look identical once names are removed), so we keep every position.
        Map<Long, List<Integer>> positionsInB = new HashMap<>();
        long[] bGrams = b.kGrams();
        for (int j = 0; j < bGrams.length; j++) {
            positionsInB.computeIfAbsent(bGrams[j], hash -> new ArrayList<>()).add(j);
        }

        List<int[]> regions = new ArrayList<>(); // {aFirstGram, aLastGram, bFirstGram, bLastGram}
        long[] aGrams = a.kGrams();
        for (int i = 0; i < aGrams.length; i++) {
            List<Integer> positions = positionsInB.get(aGrams[i]);
            if (positions == null || ignored.contains(aGrams[i]) || starter.contains(aGrams[i])) {
                continue;
            }
            int[] current = regions.isEmpty() ? null : regions.get(regions.size() - 1);
            Integer continuation = current == null || i > current[1] + k ? null
                    : closestAfter(positions, current[3], current[3] + (i - current[1]), k);
            if (continuation != null) {
                current[1] = i;
                current[3] = continuation;
            } else {
                regions.add(new int[]{i, i, positions.get(0), positions.get(0)});
            }
        }

        regions.removeIf(r -> r[1] - r[0] + k < minMatchTokens);
        regions.sort(Comparator.comparingInt((int[] r) -> r[1] - r[0]).reversed());
        List<MatchDetail.Block> blocks = new ArrayList<>();
        for (int[] r : regions) {
            blocks.add(new MatchDetail.Block(blocks.size() + 1,
                    a.tokens().get(r[0]).line(), a.tokens().get(r[1] + k - 1).line(),
                    b.tokens().get(r[2]).line(), b.tokens().get(r[3] + k - 1).line(),
                    r[1] - r[0] + k));
        }
        return new MatchDetail(match, blocks);
    }

    /** The position after {@code last} (and at most {@code k} past it) closest to {@code expected}, or null. */
    private static Integer closestAfter(List<Integer> positions, int last, int expected, int k) {
        Integer best = null;
        for (int position : positions) {
            if (position > last && position <= last + k
                    && (best == null || Math.abs(position - expected) < Math.abs(best - expected))) {
                best = position;
            }
        }
        return best;
    }
}
