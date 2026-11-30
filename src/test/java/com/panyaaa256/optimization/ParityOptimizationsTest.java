package com.panyaaa256.optimization;

import com.panyaaa256.optimization.ParityOptimizations.Feature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParityOptimizationsTest {

    @AfterEach
    void resetToDefaults() {
        ParityOptimizations.setEnabled(false);
        ParityOptimizations.setExcluded(EnumSet.noneOf(Feature.class));
    }

    @Test
    void noneAndBlankExcludeNothing() {
        assertEquals(Set.of(), ParityOptimizations.parseExcluded("none"));
        assertEquals(Set.of(), ParityOptimizations.parseExcluded(" NONE "));
        assertEquals(Set.of(), ParityOptimizations.parseExcluded(""));
    }

    @Test
    void idsAreSplitOnCommasAndSpaces() {
        assertEquals(EnumSet.of(Feature.EXPLOSION, Feature.PISTON_BORDER), ParityOptimizations.parseExcluded("explosion,piston-border"));
        assertEquals(EnumSet.of(Feature.EXPLOSION, Feature.PISTON_BORDER), ParityOptimizations.parseExcluded("piston-border, explosion"));
        assertEquals(EnumSet.of(Feature.TICKING_RANGE), ParityOptimizations.parseExcluded("Ticking-Range"));
    }

    @Test
    void unknownIdsAndNoneMixedWithIdsAreRejected() {
        assertNull(ParityOptimizations.parseExcluded("explosion,tnt"));
        assertNull(ParityOptimizations.parseExcluded("none,explosion"));
    }

    @Test
    void formatIsCanonical() {
        assertEquals("none", ParityOptimizations.formatExcluded(EnumSet.noneOf(Feature.class)));
        assertEquals("explosion,piston-border", ParityOptimizations.formatExcluded(ParityOptimizations.parseExcluded("piston-border explosion")));
        for (Feature feature : Feature.values()) {
            assertEquals(EnumSet.of(feature), ParityOptimizations.parseExcluded(ParityOptimizations.formatExcluded(EnumSet.of(feature))));
        }
    }

    @Test
    void falseTurnsEverythingOff() {
        ParityOptimizations.setEnabled(false);
        assertFalse(ParityOptimizations.explosion());
        assertFalse(ParityOptimizations.tickingRange());
        assertFalse(ParityOptimizations.pistonEntityPush());
        assertFalse(ParityOptimizations.pistonBorder());
    }

    @Test
    void trueTurnsOnEverythingNotExcluded() {
        ParityOptimizations.setExcluded(EnumSet.of(Feature.TICKING_RANGE));
        ParityOptimizations.setEnabled(true);
        assertTrue(ParityOptimizations.explosion());
        assertFalse(ParityOptimizations.tickingRange());
        assertTrue(ParityOptimizations.pistonEntityPush());
        assertTrue(ParityOptimizations.pistonBorder());
    }

    @Test
    void excludeCanChangeWhileEnabled() {
        ParityOptimizations.setEnabled(true);
        ParityOptimizations.setExcluded(EnumSet.of(Feature.EXPLOSION));
        assertFalse(ParityOptimizations.explosion());
        assertTrue(ParityOptimizations.tickingRange());
        ParityOptimizations.setExcluded(EnumSet.noneOf(Feature.class));
        assertTrue(ParityOptimizations.explosion());
    }
}
