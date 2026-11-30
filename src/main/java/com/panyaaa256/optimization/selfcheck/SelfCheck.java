package com.panyaaa256.optimization.selfcheck;

import com.panyaaa256.PanyaaaExtension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * Counts how often an optimized computation agrees with the one it replaces. A debugging aid for whoever verifies
 * the optimizations, not a rule: it is on only when the server starts with {@code -Dpanyaaa.selfcheck=true}, and
 * then every enabled optimization also runs the original code and the game uses the original result. Each comparison has a name such as {@code explosion/grid:actual}; the first mismatches of each
 * comparison are written to the log with the details needed to reproduce them.
 *
 * <p>Only the server thread records results, so no synchronization is needed.
 */
public final class SelfCheck {

    /** The JVM system property that turns the self-check on. */
    public static final String PROPERTY = "panyaaa.selfcheck";

    /** A constant, so the checks in the hot paths cost nothing once the JIT folds it away. */
    private static final boolean ENABLED = Boolean.getBoolean(PROPERTY);

    /** Mismatches logged per comparison before the log goes quiet; the counters keep counting. */
    private static final int LOGGED_MISMATCHES = 20;

    private static final Map<String, Comparison> COMPARISONS = new TreeMap<>();

    private SelfCheck() {
    }

    public static boolean enabled() {
        return ENABLED;
    }

    /** The counters of one comparison; keep the handle in a static field for comparisons made very often. */
    public static Comparison comparison(String name) {
        return COMPARISONS.computeIfAbsent(name, Comparison::new);
    }

    /**
     * @param comparison which two computations were compared
     * @param result     how they differ
     * @param detail     what to log for a mismatch; only evaluated when it is logged
     */
    public static void record(String comparison, Mismatch result, Supplier<String> detail) {
        comparison(comparison).record(result, detail);
    }

    /** One line per comparison made since the last reset: the total and the count of each kind of mismatch. */
    public static List<String> summary() {
        List<String> lines = new ArrayList<>();
        for (Comparison comparison : COMPARISONS.values()) {
            if (comparison.total() > 0) {
                lines.add(comparison.summary());
            }
        }
        return lines;
    }

    public static void reset() {
        for (Comparison comparison : COMPARISONS.values()) {
            comparison.reset();
        }
    }

    public static final class Comparison {
        private final String name;
        private final long[] counts = new long[Mismatch.values().length];

        private Comparison(String name) {
            this.name = name;
        }

        public void match() {
            this.counts[Mismatch.MATCH.ordinal()]++;
        }

        public void record(Mismatch result, Supplier<String> detail) {
            this.counts[result.ordinal()]++;
            if (result == Mismatch.MATCH) {
                return;
            }
            long mismatches = this.total() - this.counts[Mismatch.MATCH.ordinal()];
            if (mismatches <= LOGGED_MISMATCHES) {
                PanyaaaExtension.LOGGER.warn("[selfcheck] {}: {} {}", this.name, result.key(), detail.get());
            }
            if (mismatches == LOGGED_MISMATCHES) {
                PanyaaaExtension.LOGGER.warn("[selfcheck] {}: further mismatches are counted but not logged", this.name);
            }
        }

        public long count(Mismatch kind) {
            return this.counts[kind.ordinal()];
        }

        private long total() {
            long sum = 0;
            for (long n : this.counts) {
                sum += n;
            }
            return sum;
        }

        private String summary() {
            StringBuilder line = new StringBuilder(this.name).append(": ").append(this.total()).append(" checked");
            for (Mismatch kind : Mismatch.values()) {
                long n = this.counts[kind.ordinal()];
                if (n > 0) {
                    line.append(", ").append(kind.key()).append(' ').append(n);
                }
            }
            return line.toString();
        }

        private void reset() {
            Arrays.fill(this.counts, 0);
        }
    }
}
