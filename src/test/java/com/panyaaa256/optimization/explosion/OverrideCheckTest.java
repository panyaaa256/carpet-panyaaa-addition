package com.panyaaa256.optimization.explosion;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverrideCheckTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void primedTntIsPure() {
        assertTrue(ExplosionGrid.isPureEntity(PrimedTnt.class));
    }

    @Test
    void entitiesOverridingEitherMethodAreNotPure() {
        // MinecartTNT overrides both methods; WitherSkull only getBlockExplosionResistance.
        assertFalse(ExplosionGrid.isPureEntity(MinecartTNT.class));
        assertFalse(ExplosionGrid.isPureEntity(WitherSkull.class));
    }

    // Production 1.21.11 runs with intermediary names, which the dev environment never sees. These classes stand in
    // for that: the method names are arbitrary, and only the signature identifies the method.

    static class Base {
        public float method_1(String a, int b) {
            return 0.0F;
        }

        public float otherReturn(String a, long b) {
            return 0.0F;
        }
    }

    static class Inherits extends Base {
    }

    static class Overrides extends Inherits {
        @Override
        public float method_1(String a, int b) {
            return 1.0F;
        }
    }

    static class Ambiguous {
        public float first(String a, int b) {
            return 0.0F;
        }

        public float second(String a, int b) {
            return 0.0F;
        }
    }

    @Test
    void findsMethodBySignatureWhateverItsName() {
        OverrideCheck check = OverrideCheck.of(Base.class, float.class, String.class, int.class);
        assertTrue(check.notOverriddenBy(Base.class));
        assertTrue(check.notOverriddenBy(Inherits.class));
        assertFalse(check.notOverriddenBy(Overrides.class));
    }

    @Test
    void neverPassesWhenTheSignatureIsMissingOrAmbiguous() {
        assertFalse(OverrideCheck.of(Base.class, boolean.class, String.class, int.class).notOverriddenBy(Base.class));
        assertFalse(OverrideCheck.of(Ambiguous.class, float.class, String.class, int.class).notOverriddenBy(Ambiguous.class));
    }
}
