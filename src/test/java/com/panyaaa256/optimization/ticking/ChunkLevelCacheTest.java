package com.panyaaa256.optimization.ticking;

import com.panyaaa256.utils.ChunkPositions;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChunkLevelCacheTest {

    private static final byte DEFAULT_LEVEL = 33;

    /** Same storage rule as {@code SimulationChunkTracker.setLevel}, followed by the mixin's refresh. */
    private static void setLevel(Long2ByteOpenHashMap map, ChunkLevelCache cache, long node, int level) {
        if (level >= DEFAULT_LEVEL) {
            map.remove(node);
        } else {
            map.put(node, (byte) level);
        }
        cache.onSet(map, node);
    }

    private static Long2ByteOpenHashMap newMap() {
        Long2ByteOpenHashMap map = new Long2ByteOpenHashMap();
        map.defaultReturnValue(DEFAULT_LEVEL);
        return map;
    }

    @Test
    void alwaysAgreesWithTheMapUnderRandomUpdates() {
        Long2ByteOpenHashMap map = newMap();
        ChunkLevelCache cache = new ChunkLevelCache();
        Random random = new Random(5);
        for (int i = 0; i < 2_000_000; i++) {
            // About 16 000 distinct chunks, more than the cache holds, so entries are evicted and refilled.
            long node = ChunkPositions.pack(random.nextInt(128) - 64, random.nextInt(128) - 64);
            if (random.nextInt(8) == 0) {
                setLevel(map, cache, node, random.nextInt(40));
            } else {
                assertEquals(map.get(node), cache.get(map, node), "chunk " + ChunkPositions.unpack(node));
            }
        }
    }

    @Test
    void removalReturnsTheDefaultLevel() {
        Long2ByteOpenHashMap map = newMap();
        ChunkLevelCache cache = new ChunkLevelCache();
        long node = ChunkPositions.pack(3, -7);
        setLevel(map, cache, node, 31);
        assertEquals(31, cache.get(map, node));
        setLevel(map, cache, node, 34);
        assertEquals(DEFAULT_LEVEL, cache.get(map, node));
    }

    @Test
    void theEmptyMarkerIsNeverServedFromTheCache() {
        Long2ByteOpenHashMap map = newMap();
        ChunkLevelCache cache = new ChunkLevelCache();
        map.put(ChunkLevelCache.EMPTY, (byte) 5);
        assertEquals(5, cache.get(map, ChunkLevelCache.EMPTY));
    }

    @Test
    void otherThreadsReadTheMap() throws InterruptedException {
        Long2ByteOpenHashMap map = newMap();
        ChunkLevelCache cache = new ChunkLevelCache();
        long node = ChunkPositions.pack(1, 1);
        setLevel(map, cache, node, 20);
        assertEquals(20, cache.get(map, node));
        // Changed behind the cache's back: only a thread that bypasses the cache can see it.
        map.put(node, (byte) 10);
        AtomicInteger seen = new AtomicInteger();
        Thread other = new Thread(() -> seen.set(cache.get(map, node)));
        other.start();
        other.join();
        assertEquals(10, seen.get());
    }
}
