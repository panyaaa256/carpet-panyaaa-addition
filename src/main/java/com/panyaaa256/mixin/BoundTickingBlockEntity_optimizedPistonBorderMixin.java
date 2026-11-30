package com.panyaaa256.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.panyaaa256.optimization.ParityOptimizations;
import com.panyaaa256.optimization.selfcheck.Mismatch;
import com.panyaaa256.optimization.selfcheck.SelfCheck;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The {@code piston-border} part of {@code parityOptimizations}. Lithium redirects this call to a cached world border check, which registers
 * a listener on the world border the first time each block entity ticks. A moving piston block entity lives for 2–3
 * ticks, so the registration is wasted; for those, vanilla's check (whose border test is a few comparisons) is used
 * directly. Lithium's cache returns what vanilla's check returns, so the result is the same either way.
 */
@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
public abstract class BoundTickingBlockEntity_optimizedPistonBorderMixin {

    @Unique
    private static final SelfCheck.Comparison PANYAAA$CHECK = SelfCheck.comparison("piston-border/direct:actual");

    @Shadow
    @Final
    private BlockEntity blockEntity;

    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunk;isTicking(Lnet/minecraft/core/BlockPos;)Z")
    )
    private boolean panyaaa$checkPistonDirectly(LevelChunk chunk, BlockPos pos, Operation<Boolean> original) {
        if (!ParityOptimizations.pistonBorder() || !(this.blockEntity instanceof PistonMovingBlockEntity)) {
            return original.call(chunk, pos);
        }
        boolean direct = ((LevelChunkInvoker) chunk).panyaaa$isTicking(pos);
        if (SelfCheck.enabled()) {
            boolean actual = original.call(chunk, pos);
            if (actual == direct) {
                PANYAAA$CHECK.match();
            } else {
                PANYAAA$CHECK.record(Mismatch.VALUE, () -> "piston at " + pos.toShortString() + " direct " + direct + " actual " + actual);
            }
            return actual;
        }
        return direct;
    }
}
