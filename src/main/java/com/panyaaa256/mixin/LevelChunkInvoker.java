package com.panyaaa256.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LevelChunk.class)
public interface LevelChunkInvoker {

    /** Vanilla's check, untouched by mods that redirect the call inside the block entity tick. */
    @Invoker("isTicking")
    boolean panyaaa$isTicking(BlockPos pos);
}
