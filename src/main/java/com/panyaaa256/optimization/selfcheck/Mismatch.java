package com.panyaaa256.optimization.selfcheck;

/**
 * How far apart two results are, from the most to the least severe. A comparison reports the first kind that
 * applies, so {@link #ORDER} implies the sets are equal and {@link #AIR} implies the order is equal too.
 */
public enum Mismatch {
    /** Identical results. */
    MATCH,
    /** The positions (air excluded) are different sets. */
    SET,
    /** Same set, different order. */
    ORDER,
    /** Same positions in the same order, but a different number of air positions (changes the shuffle's RNG use). */
    AIR,
    /** Only the count returned by {@code explode()} differs. */
    COUNT,
    /** A single value (not a list of positions) differs. */
    VALUE;

    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
