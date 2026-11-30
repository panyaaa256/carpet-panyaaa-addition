package com.panyaaa256.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EntityBasedExplosionDamageCalculator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityBasedExplosionDamageCalculator.class)
public interface EntityBasedExplosionDamageCalculatorAccessor {

    @Accessor("source")
    Entity panyaaa$getSource();
}
