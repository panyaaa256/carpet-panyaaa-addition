package com.panyaaa256.mixin;

import com.panyaaa256.optimization.ParityOptimizations;
import com.panyaaa256.optimization.ticking.ChunkLevelCache;
import it.unimi.dsi.fastutil.longs.Long2ByteMap;
import net.minecraft.server.level.SimulationChunkTracker;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The {@code ticking-range} part of {@code parityOptimizations}. Every {@code DistanceManager.inEntityTickingRange} and
 * {@code inBlockTickingRange} call (entities, block entities through Lithium too, block events, {@code ChunkMap.tick})
 * ends in {@code getLevel(long)}, so the cache sits there. A redirect keeps the hot path free of callback objects.
 */
@Mixin(SimulationChunkTracker.class)
public abstract class SimulationChunkTracker_optimizedTickingRangeMixin {

    @Shadow
    @Final
    protected Long2ByteMap chunks;

    @Unique
    private final ChunkLevelCache panyaaa$cache = new ChunkLevelCache();

    @Redirect(
            method = "getLevel(J)I",
            at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/longs/Long2ByteMap;get(J)B", remap = false)
    )
    private byte panyaaa$getCached(Long2ByteMap map, long node) {
        return ParityOptimizations.tickingRange() ? this.panyaaa$cache.get(map, node) : map.get(node);
    }

    /** Runs whether or not the optimization is on, so the cache is already correct when it gets enabled. */
    @Inject(method = "setLevel(JI)V", at = @At("TAIL"))
    private void panyaaa$refreshCache(long node, int level, CallbackInfo ci) {
        this.panyaaa$cache.onSet(this.chunks, node);
    }
}
