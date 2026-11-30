package com.panyaaa256.optimization.selfcheck;

import com.panyaaa256.PanyaaaExtension;
import com.panyaaa256.PanyaaaSetting;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * Counts how often an optimized computation agrees with the one it replaces while {@code optimizedRulesSelfCheck}
 * is on. Each comparison has a name such as {@code explosion/grid-lithium:actual}; the first mismatches of each
 * comparison are written to the log with the details needed to reproduce them.
 *
 * <p>Only the server thread records results, so no synchronization is needed.
 */
public final class SelfCheck {

    /** Mismatches logged per comparison before the log goes quiet; the counters keep counting. */
    private static final int LOGGED_MISMATCHES = 20;

    private static final Map<String, Map<Mismatch, Long>> COUNTS = new TreeMap<>();

    private SelfCheck() {
    }

    public static boolean enabled() {
        return PanyaaaSetting.optimizedRulesSelfCheck;
    }

    /**
     * @param comparison which two computations were compared
     * @param result     how they differ
     * @param detail     what to log for a mismatch; only evaluated when it is logged
     */
    public static void record(String comparison, Mismatch result, Supplier<String> detail) {
        Map<Mismatch, Long> counts = COUNTS.computeIfAbsent(comparison, k -> new EnumMap<>(Mismatch.class));
        counts.merge(result, 1L, Long::sum);
        if (result == Mismatch.MATCH) {
            return;
        }
        long mismatches = total(counts) - counts.getOrDefault(Mismatch.MATCH, 0L);
        if (mismatches <= LOGGED_MISMATCHES) {
            PanyaaaExtension.LOGGER.warn("[selfcheck] {}: {} {}", comparison, result.key(), detail.get());
        }
        if (mismatches == LOGGED_MISMATCHES) {
            PanyaaaExtension.LOGGER.warn("[selfcheck] {}: further mismatches are counted but not logged", comparison);
        }
    }

    /** One line per comparison: the total and the count of each kind of mismatch that occurred. */
    public static List<String> summary() {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, Map<Mismatch, Long>> entry : COUNTS.entrySet()) {
            Map<Mismatch, Long> counts = entry.getValue();
            StringBuilder line = new StringBuilder(entry.getKey()).append(": ").append(total(counts)).append(" checked");
            for (Mismatch kind : Mismatch.values()) {
                long n = counts.getOrDefault(kind, 0L);
                if (n > 0) {
                    line.append(", ").append(kind.key()).append(' ').append(n);
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }

    public static void reset() {
        COUNTS.clear();
    }

    private static long total(Map<Mismatch, Long> counts) {
        long sum = 0;
        for (long n : counts.values()) {
            sum += n;
        }
        return sum;
    }
}
