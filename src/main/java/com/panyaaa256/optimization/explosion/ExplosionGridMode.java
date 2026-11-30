package com.panyaaa256.optimization.explosion;

/**
 * Which implementation the grid reproduces exactly. The game picks the one that would run without this mod
 * ({@link LithiumExplosionCompat#gridMode()}), so the result never changes.
 */
public enum ExplosionGridMode {
    /** Same result as Lithium's {@code world.explosions.block_raycast}. */
    LITHIUM,
    /** Same result as vanilla's {@code ServerExplosion.calculateExplodedPositions}. */
    VANILLA
}
