package com.panyaaa256.utils;

import net.minecraft.world.level.ChunkPos;

import java.util.function.Consumer;

public record ChunkRange(int minX, int minZ, int maxX, int maxZ) {

    public static ChunkRange of(ChunkPos a, ChunkPos b) {
        return new ChunkRange(
                Math.min(a.x(), b.x()), Math.min(a.z(), b.z()),
                Math.max(a.x(), b.x()), Math.max(a.z(), b.z())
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
        return pos.x() >= minX && pos.x() <= maxX
                && pos.z() >= minZ && pos.z() <= maxZ;
    }

    public void forEach(Consumer<ChunkPos> action) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                action.accept(new ChunkPos(x, z));
            }
        }
    }
}