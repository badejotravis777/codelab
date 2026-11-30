package com.codelab.similarity;

import com.codelab.source.JavaTokenizer;
import com.codelab.source.Token;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Turns source code into a small set of fingerprints using <b>winnowing</b>
 * (Schleimer, Wilkerson &amp; Aiken, 2003), the algorithm behind the MOSS plagiarism detector.
 *
 * <p>The steps, for {@code k = 12} and {@code window = 6}:
 * <ol>
 *   <li><b>Tokenize and normalise.</b> Every variable, method and class name becomes {@code $},
 *       every number {@code 0}, every string {@code ""}. Renaming {@code total} to {@code sum} or
 *       changing a message therefore changes nothing. Comments and spacing are already gone.</li>
 *   <li><b>Hash every k-gram</b>: tokens 0-11, 1-12, 2-13, ... each become one 64-bit number.</li>
 *   <li><b>Winnow</b>: slide a window over 6 consecutive hashes and keep the smallest one in each
 *       window. This keeps roughly 1 hash in 3, yet <em>guarantees</em> that any copied run of
 *       at least {@code k + window - 1 = 17} tokens shares at least one kept hash.</li>
 * </ol>
 */
final class Fingerprinter {

    private final int k;
    private final int window;

    Fingerprinter(int k, int window) {
        if (k < 2 || window < 1) {
            throw new IllegalArgumentException("k must be at least 2 and window at least 1");
        }
        this.k = k;
        this.window = window;
    }

    int k() {
        return k;
    }

    /**
     * A program, ready to compare.
     *
     * @param tokens       the program's tokens
     * @param kGrams       the hash of every k-gram: {@code kGrams[i]} covers tokens {@code i .. i+k-1}
     * @param allHashes    the same hashes as a set, for exact measuring
     * @param fingerprints the winnowed sample, used to find candidate pairs and common code quickly
     * @param hashes       the winnowed hashes as a set
     * @param shapeHash    one hash of the whole normalised program: equal shape hashes mean the
     *                     programs are identical apart from names, literals, spacing and comments
     */
    record Program(String id, List<Token> tokens, long[] kGrams, Set<Long> allHashes,
                   List<Fingerprint> fingerprints, Set<Long> hashes, long shapeHash) {
    }

    Program fingerprint(String id, String source) {
        List<Token> tokens = JavaTokenizer.tokenize(source);
        long[] kGrams = kGramHashes(tokens);
        Set<Long> allHashes = new HashSet<>();
        for (long hash : kGrams) {
            allHashes.add(hash);
        }
        List<Fingerprint> kept = winnow(kGrams);
        Set<Long> keptHashes = new HashSet<>();
        for (Fingerprint fingerprint : kept) {
            keptHashes.add(fingerprint.hash());
        }
        return new Program(id, tokens, kGrams, allHashes, kept, keptHashes, shapeHash(tokens));
    }

    private static long shapeHash(List<Token> tokens) {
        long hash = 17;
        for (Token token : tokens) {
            hash = hash * 1_000_003L + fnv1a(normalize(token));
        }
        return mix(hash);
    }

    /** The normalised form of a token: names and literals lose their actual text. */
    static String normalize(Token token) {
        return switch (token.type()) {
            case IDENTIFIER -> "$";
            case NUMBER -> "0";
            case STRING -> "\"\"";
            case CHAR -> "''";
            case KEYWORD, SYMBOL -> token.text();
        };
    }

    private long[] kGramHashes(List<Token> tokens) {
        int count = tokens.size() - k + 1;
        if (count <= 0) {
            return new long[0];
        }
        long[] tokenHashes = new long[tokens.size()];
        for (int i = 0; i < tokens.size(); i++) {
            tokenHashes[i] = fnv1a(normalize(tokens.get(i)));
        }
        long[] hashes = new long[count];
        for (int start = 0; start < count; start++) {
            long hash = 17;
            for (int i = start; i < start + k; i++) {
                hash = hash * 1_000_003L + tokenHashes[i];
            }
            hashes[start] = mix(hash);
        }
        return hashes;
    }

    /** Keeps the smallest hash of each window (the rightmost one on ties), without repeats. */
    List<Fingerprint> winnow(long[] hashes) {
        List<Fingerprint> kept = new ArrayList<>();
        if (hashes.length == 0) {
            return kept;
        }
        int size = Math.min(window, hashes.length);
        int lastKept = -1;
        for (int start = 0; start + size <= hashes.length; start++) {
            int smallest = start;
            for (int i = start; i < start + size; i++) {
                if (hashes[i] <= hashes[smallest]) {
                    smallest = i;
                }
            }
            if (smallest != lastKept) {
                kept.add(new Fingerprint(hashes[smallest], smallest, smallest + k - 1));
                lastKept = smallest;
            }
        }
        return kept;
    }

    /** FNV-1a: a simple, fast and well-spread hash for short strings. */
    private static long fnv1a(String text) {
        long hash = 0xcbf29ce484222325L;
        for (byte b : text.getBytes(StandardCharsets.UTF_8)) {
            hash ^= b;
            hash *= 0x100000001b3L;
        }
        return hash;
    }

    /** Scrambles the bits so that similar inputs give very different hashes (from MurmurHash3). */
    private static long mix(long hash) {
        hash ^= hash >>> 33;
        hash *= 0xff51afd7ed558ccdL;
        hash ^= hash >>> 33;
        hash *= 0xc4ceb9fe1a85ec53L;
        hash ^= hash >>> 33;
        return hash;
    }
}
