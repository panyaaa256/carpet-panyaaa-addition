package com.panyaaa256.utils;

import net.minecraft.world.level.ChunkPos;

import java.util.function.Consumer;

public record ChunkRange(int minX, int minZ, int maxX, int maxZ) {

    public static ChunkRange of(ChunkPos a, ChunkPos b) {
        return new ChunkRange(
                Math.min(ChunkPositions.x(a), ChunkPositions.x(b)), Math.min(ChunkPositions.z(a), ChunkPositions.z(b)),
                Math.max(ChunkPositions.x(a), ChunkPositions.x(b)), Math.max(ChunkPositions.z(a), ChunkPositions.z(b))
        );
    }

    public ChunkPos min() {
        return new ChunkPos(minX, minZ);
    }

    public ChunkPos max() {
        return new ChunkPos(maxX, maxZ);
    }

    public int width() {
        return maxX - minX + 1;
    }

    public int height() {
        return maxZ - minZ + 1;
    }

    public long count() {
        return (long) width() * height();
    }

    public boolean contains(ChunkPos pos) {
        return ChunkPositions.x(pos) >= minX && ChunkPositions.x(pos) <= maxX
                && ChunkPositions.z(pos) >= minZ && ChunkPositions.z(pos) <= maxZ;
    }

    public void forEach(Consumer<ChunkPos> action) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                action.accept(new ChunkPos(x, z));
            }
        }
    }
}