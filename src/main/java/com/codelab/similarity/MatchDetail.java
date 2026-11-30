package com.codelab.similarity;

import java.util.List;

/**
 * Everything needed to show two programs side by side with the shared parts highlighted.
 *
 * @param match  the overall percentages
 * @param blocks the shared regions, largest first; block {@code i} in one program corresponds
 *               to block {@code i} in the other
 */
public record MatchDetail(Match match, List<Block> blocks) {

    /**
     * One shared region: lines {@code firstStart..firstEnd} of the first program look like
     * lines {@code secondStart..secondEnd} of the second.
     */
    public record Block(int number, int firstStart, int firstEnd, int secondStart, int secondEnd, int tokens) {
    }

    public MatchDetail {
        blocks = List.copyOf(blocks);
    }

    /** The number of the block that covers a line of the first program, or 0 if none does. */
    public int blockForFirstLine(int line) {
        for (Block block : blocks) {
            if (line >= block.firstStart() && line <= block.firstEnd()) {
                return block.number();
            }
        }
        return 0;
    }

    /** The number of the block that covers a line of the second program, or 0 if none does. */
    public int blockForSecondLine(int line) {
        for (Block block : blocks) {
            if (line >= block.secondStart() && line <= block.secondEnd()) {
                return block.number();
            }
        }
        return 0;
    }
}
