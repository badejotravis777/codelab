package com.codelab.similarity;

/**
 * How much two programs have in common.
 *
 * @param first       id of the first program
 * @param second      id of the second program
 * @param firstShare  fraction (0.0-1.0) of the first program's own code that also appears in the second
 * @param secondShare fraction of the second program's own code that also appears in the first
 */
public record Match(String first, String second, double firstShare, double secondShare) {

    /** How worried a lecturer should be. These are prompts to look closer, never proof. */
    public enum Level { HIGH, MEDIUM, LOW }

    /** The larger of the two shares: if most of a short program sits inside a longer one, that matters. */
    public double score() {
        return Math.max(firstShare, secondShare);
    }

    public int percent() {
        return (int) Math.round(score() * 100);
    }

    public Level level() {
        if (score() >= 0.7) {
            return Level.HIGH;
        }
        return score() >= 0.4 ? Level.MEDIUM : Level.LOW;
    }
}
