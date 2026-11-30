package com.panyaaa256.optimization.explosion;

/** Values of {@code optimizedExplosionGrid}: off, or which implementation the grid reproduces exactly. */
public enum ExplosionGridMode {
    FALSE,
    /** Same result as Lithium's {@code world.explosions.block_raycast} (falls back to {@link #VANILLA} without it). */
    LITHIUM,
    /** Same result as vanilla's {@code ServerExplosion.calculateExplodedPositions}. */
    VANILLA
}
