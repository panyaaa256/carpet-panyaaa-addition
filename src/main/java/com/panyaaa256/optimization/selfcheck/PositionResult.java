package com.panyaaa256.optimization.selfcheck;

import java.util.Arrays;

/**
 * A list of block positions reduced to what the self-check compares.
 *
 * @param solid  the non-air positions ({@code BlockPos.asLong}) in list order
 * @param air    how many air positions the list holds, or the explosion counted without listing them
 * @param count  the value {@code explode()} returns, or {@link #UNKNOWN_COUNT} when it is not known yet
 */
public record PositionResult(long[] solid, int air, int count) {

    public static final int UNKNOWN_COUNT = -1;

    public PositionResult withCount(int newCount) {
        return new PositionResult(this.solid, this.air, newCount);
    }

    /** Classifies how {@code b} differs from {@code a}; see {@link Mismatch} for the order of the checks. */
    public static Mismatch compare(PositionResult a, PositionResult b) {
        if (a.solid.length != b.solid.length) {
            return Mismatch.SET;
        }
        if (!Arrays.equals(a.solid, b.solid)) {
            long[] sortedA = a.solid.clone();
            long[] sortedB = b.solid.clone();
            Arrays.sort(sortedA);
            Arrays.sort(sortedB);
            return Arrays.equals(sortedA, sortedB) ? Mismatch.ORDER : Mismatch.SET;
        }
        if (a.air != b.air) {
            return Mismatch.AIR;
        }
        if (a.count != UNKNOWN_COUNT && b.count != UNKNOWN_COUNT && a.count != b.count) {
            return Mismatch.COUNT;
        }
        return Mismatch.MATCH;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof PositionResult other
                && Arrays.equals(this.solid, other.solid) && this.air == other.air && this.count == other.count;
    }

    @Override
    public int hashCode() {
        return 31 * (31 * Arrays.hashCode(this.solid) + this.air) + this.count;
    }

    @Override
    public String toString() {
        return "PositionResult[solid=" + this.solid.length + ", air=" + this.air + ", count=" + this.count + "]";
    }
}
