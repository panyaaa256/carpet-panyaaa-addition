package com.panyaaa256.optimization;

import com.panyaaa256.optimization.ParityOptimizations.Feature;
import com.panyaaa256.optimization.ParityOptimizations.Mode;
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
        ParityOptimizations.setMode(Mode.FALSE);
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
        ParityOptimizations.setMode(Mode.FALSE);
        assertFalse(ParityOptimizations.explosion());
        assertFalse(ParityOptimizations.tickingRange());
        assertFalse(ParityOptimizations.pistonEntityPush());
        assertFalse(ParityOptimizations.pistonBorder());
        assertFalse(ParityOptimizations.selfCheck());
    }

    @Test
    void trueTurnsOnEverythingNotExcluded() {
        ParityOptimizations.setExcluded(EnumSet.of(Feature.TICKING_RANGE));
        ParityOptimizations.setMode(Mode.TRUE);
        assertTrue(ParityOptimizations.explosion());
        assertFalse(ParityOptimizations.tickingRange());
        assertTrue(ParityOptimizations.pistonEntityPush());
        assertTrue(ParityOptimizations.pistonBorder());
        assertFalse(ParityOptimizations.selfCheck());
    }

    @Test
    void selfcheckAlsoTurnsTheOptimizationsOn() {
        ParityOptimizations.setMode(Mode.SELFCHECK);
        ParityOptimizations.setExcluded(EnumSet.of(Feature.EXPLOSION));
        assertFalse(ParityOptimizations.explosion());
        assertTrue(ParityOptimizations.tickingRange());
        assertTrue(ParityOptimizations.selfCheck());
    }
}
