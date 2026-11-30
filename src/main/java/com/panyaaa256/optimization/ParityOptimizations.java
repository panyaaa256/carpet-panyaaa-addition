package com.panyaaa256.optimization;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.StringJoiner;

/**
 * The switches behind {@code parityOptimizations} and {@code parityOptimizationsExclude}. Every optimization here is
 * Parity: the game gives the same result as without this mod, with or without Lithium. Optimizations that change
 * random sequences or ordering do not belong here and get rules of their own.
 *
 * <p>The rule validators call {@link #setEnabled} and {@link #setExcluded}, and the hot paths read the precomputed
 * booleans. Carpet runs validators for every change, including when it loads {@code carpet.conf} (unlike rule
 * observers, which it skips there), so the booleans always follow the rules.
 */
public final class ParityOptimizations {

    /** One optimization each; the ids are what {@code parityOptimizationsExclude} takes and the self-check prints. */
    public enum Feature {
        EXPLOSION("explosion"),
        TICKING_RANGE("ticking-range"),
        PISTON_ENTITY_PUSH("piston-entity-push"),
        PISTON_BORDER("piston-border");

        private final String id;

        Feature(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }
    }

    /** The value of {@code parityOptimizationsExclude} that excludes nothing. */
    public static final String NONE = "none";

    private static boolean enabled;
    private static Set<Feature> excluded = EnumSet.noneOf(Feature.class);

    private static boolean explosion;
    private static boolean tickingRange;
    private static boolean pistonEntityPush;
    private static boolean pistonBorder;

    private ParityOptimizations() {
    }

    public static boolean explosion() {
        return explosion;
    }

    public static boolean tickingRange() {
        return tickingRange;
    }

    public static boolean pistonEntityPush() {
        return pistonEntityPush;
    }

    public static boolean pistonBorder() {
        return pistonBorder;
    }

    public static void setEnabled(boolean newEnabled) {
        enabled = newEnabled;
        update();
    }

    public static void setExcluded(Set<Feature> newExcluded) {
        excluded = newExcluded.isEmpty() ? EnumSet.noneOf(Feature.class) : EnumSet.copyOf(newExcluded);
        update();
    }

    private static void update() {
        explosion = enabled && !excluded.contains(Feature.EXPLOSION);
        tickingRange = enabled && !excluded.contains(Feature.TICKING_RANGE);
        pistonEntityPush = enabled && !excluded.contains(Feature.PISTON_ENTITY_PUSH);
        pistonBorder = enabled && !excluded.contains(Feature.PISTON_BORDER);
    }

    /**
     * Parses {@code none} or feature ids separated by commas or spaces.
     *
     * @return the features, or null if any id is unknown or {@code none} is mixed with ids
     */
    public static Set<Feature> parseExcluded(String value) {
        Set<Feature> features = EnumSet.noneOf(Feature.class);
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty() || trimmed.equals(NONE)) {
            return features;
        }
        for (String id : trimmed.split("[,\\s]+")) {
            Feature feature = byId(id);
            if (feature == null) {
                return null;
            }
            features.add(feature);
        }
        return features;
    }

    /** The canonical rule value for {@code features}: {@code none}, or the ids in declaration order. */
    public static String formatExcluded(Set<Feature> features) {
        if (features.isEmpty()) {
            return NONE;
        }
        StringJoiner joiner = new StringJoiner(",");
        for (Feature feature : Feature.values()) {
            if (features.contains(feature)) {
                joiner.add(feature.id());
            }
        }
        return joiner.toString();
    }

    private static Feature byId(String id) {
        for (Feature feature : Feature.values()) {
            if (feature.id().equals(id)) {
                return feature;
            }
        }
        return null;
    }
}
