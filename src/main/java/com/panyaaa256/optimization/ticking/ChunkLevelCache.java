package com.panyaaa256.optimization.ticking;

import com.panyaaa256.optimization.selfcheck.Mismatch;
import com.panyaaa256.optimization.selfcheck.SelfCheck;
import com.panyaaa256.utils.ChunkPositions;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.longs.Long2ByteMap;

import java.util.Arrays;

/**
 * A small direct-mapped cache in front of {@code SimulationChunkTracker.chunks}, the large hash map every
 * "may this chunk tick?" check reads. The map covers every chunk with a ticket, so its arrays outgrow the CPU caches
 * and each lookup waits on memory; this cache stays small enough to be hit from L1.
 *
 * <p>The cache is write-through: {@link #onSet} refreshes the entry whenever the tracker stores a level, so a hit
 * is always equal to what the map holds and nothing has to be dropped between ticks.
 *
 * <p>Only the thread that created the tracker (the server thread) uses the cache, because two arrays cannot be
 * updated atomically; other threads read the map as before.
 */
public final class ChunkLevelCache {

    public static final String SELF_CHECK = "ticking-range/cache:map";

    /**
     * 32 KiB of keys. In a micro-benchmark over a 40 000-chunk map this was 2.5–3× faster than the map for up to
     * ~800 distinct chunks, still faster at ~3000, and slightly slower at ~10 000; 1024 entries lost already at ~3000.
     */
    static final int SIZE = 4096;
    private static final int MASK = SIZE - 1;
    /** Marks empty entries; never a real chunk (z would be 2^31 - 1), and asked-for keys equal to it skip the cache. */
    static final long EMPTY = Long.MAX_VALUE;
    private static final SelfCheck.Comparison CHECK = SelfCheck.comparison(SELF_CHECK);

    private final long[] keys = new long[SIZE];
    private final byte[] levels = new byte[SIZE];
    private final Thread owner = Thread.currentThread();

    public ChunkLevelCache() {
        Arrays.fill(this.keys, EMPTY);
    }

    /** {@code map.get(node)}, from the cache when possible. */
    public byte get(Long2ByteMap map, long node) {
        if (node == EMPTY || Thread.currentThread() != this.owner) {
            return map.get(node);
        }
        int index = index(node);
        if (this.keys[index] == node) {
            byte level = this.levels[index];
            if (SelfCheck.enabled()) {
                check(map, node, level);
            }
            return level;
        }
        byte level = map.get(node);
        this.keys[index] = node;
        this.levels[index] = level;
        return level;
    }

    /** Call after the tracker changed the level of {@code node} in {@code map}. */
    public void onSet(Long2ByteMap map, long node) {
        int index = index(node);
        if (this.keys[index] == node) {
            this.levels[index] = map.get(node);
        }
    }

    private static int index(long node) {
        return (int) HashCommon.mix(node) & MASK;
    }

    private static void check(Long2ByteMap map, long node, byte cached) {
        byte actual = map.get(node);
        if (actual == cached) {
            CHECK.match();
        } else {
            CHECK.record(Mismatch.VALUE, () -> "chunk " + ChunkPositions.unpack(node) + " cached " + cached + " map " + actual);
        }
    }
}
