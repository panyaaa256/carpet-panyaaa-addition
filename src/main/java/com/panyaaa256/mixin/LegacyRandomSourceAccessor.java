package com.panyaaa256.mixin;

import net.minecraft.world.level.levelgen.LegacyRandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.atomic.AtomicLong;

/** Lets the self-check save and restore the level's random state around the computations it compares. */
@Mixin(LegacyRandomSource.class)
public interface LegacyRandomSourceAccessor {

    @Accessor("seed")
    AtomicLong panyaaa$getSeed();
}
