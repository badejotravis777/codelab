package com.codelab.similarity;

/**
 * A fingerprint: the hash of a run of {@code k} consecutive tokens, plus where that run is.
 *
 * @param hash       a 64-bit number summarising the k tokens
 * @param firstToken index of the first token covered
 * @param lastToken  index of the last token covered
 */
public record Fingerprint(long hash, int firstToken, int lastToken) {
}
