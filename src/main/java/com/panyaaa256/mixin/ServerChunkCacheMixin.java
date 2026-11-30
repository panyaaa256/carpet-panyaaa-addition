package com.panyaaa256.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.panyaaa256.PanyaaaSetting;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheMixin {

    /**
     * Before 1.21.5, {@code ServerLevel#tickChunk} (thunder, precipitation and random ticks) only ran on chunks
     * close enough to a player for mob spawning. Since 1.21.5 it runs on every block-ticking chunk.
     * When the rule is enabled we feed the original consumer with spawning chunks instead, restoring the old range.
     */
    @WrapOperation(
            //? if >=26.3 {
            method = "tickChunks(Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            //?} else {
            /*method = "tickChunks(Lnet/minecraft/util/profiling/ProfilerFiller;J)V",
            *///?}
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ChunkMap;forEachBlockTickingChunk(Ljava/util/function/Consumer;)V"
            )
    )
    private void panyaaa$restrictTickChunkToSpawningChunks(ChunkMap chunkMap, Consumer<LevelChunk> consumer, Operation<Void> original) {
        if (!PanyaaaSetting.legacyRandomTickRange) {
            original.call(chunkMap, consumer);
            return;
        }
        List<LevelChunk> spawningChunks = new ArrayList<>();
        ((ChunkMapInvoker) chunkMap).panyaaa$collectSpawningChunks(spawningChunks);
        spawningChunks.forEach(consumer);
    }
}
