package com.panyaaa256.utils;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

/** {@link ChunkPos} became a record in 26.1; this keeps the version difference in one place. */
public final class ChunkPositions {

    private ChunkPositions() {
    }

    public static int x(ChunkPos pos) {
        //? if >=26.1 {
        return pos.x();
        //?} else {
        /*return pos.x;
        *///?}
    }

    public static int z(ChunkPos pos) {
        //? if >=26.1 {
        return pos.z();
        //?} else {
        /*return pos.z;
        *///?}
    }

    public static long pack(ChunkPos pos) {
        //? if >=26.1 {
        return pos.pack();
        //?} else {
        /*return pos.toLong();
        *///?}
    }

    public static long pack(int x, int z) {
        //? if >=26.1 {
        return ChunkPos.pack(x, z);
        //?} else {
        /*return ChunkPos.asLong(x, z);
        *///?}
    }

    public static ChunkPos unpack(long packed) {
        //? if >=26.1 {
        return ChunkPos.unpack(packed);
        //?} else {
        /*return new ChunkPos(packed);
        *///?}
    }

    public static ChunkPos containing(BlockPos pos) {
        //? if >=26.1 {
        return ChunkPos.containing(pos);
        //?} else {
        /*return new ChunkPos(pos);
        *///?}
    }
}
