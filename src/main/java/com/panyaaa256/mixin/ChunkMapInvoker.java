package com.panyaaa256.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** {@code collectSpawningChunks} is package-private before 26.2. */
@Mixin(ChunkMap.class)
public interface ChunkMapInvoker {

    @Invoker("collectSpawningChunks")
    void panyaaa$collectSpawningChunks(List<LevelChunk> chunks);
}
