package com.panyaaa256.optimization.explosion;

import com.panyaaa256.PanyaaaExtension;
import net.minecraft.world.level.ServerExplosion;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;

/**
 * Reads the state Lithium's {@code world.explosions.block_raycast} keeps on each explosion, without depending on
 * Lithium at compile time.
 *
 * <p>Lithium's {@code skipAirBlocks} byte is 0 when air is collected like vanilla does, 1 when air is skipped but
 * counted for the {@code explode()} return value, and 2 when air is skipped and not counted (no player nearby).
 */
public final class LithiumExplosionCompat {

    public static final int KEEP_AIR = 0;
    public static final int SKIP_AND_COUNT_AIR = 1;
    public static final int SKIP_AIR = 2;

    private static final String LITHIUM_EXPLOSION = "net.caffeinemc.mods.lithium.common.explosion.LithiumExplosion";

    /** Null without Lithium's block raycast, and also when its internals have a shape this mod does not know. */
    private static final VarHandle SKIP_AIR_BLOCKS;
    /** What the grid reproduces, or null when it must stay off because Lithium's raycast cannot be reproduced. */
    private static final ExplosionGridMode GRID_MODE;

    static {
        Lookup lookup = lookup();
        SKIP_AIR_BLOCKS = lookup.skipAirBlocks;
        GRID_MODE = lookup.gridMode;
    }

    private LithiumExplosionCompat() {
    }

    /**
     * {@link ExplosionGridMode#LITHIUM} when Lithium's block raycast is active, {@link ExplosionGridMode#VANILLA}
     * when it is not, and null when it is active in a shape this mod does not reproduce (the grid stays off then,
     * because running it as vanilla would change the result).
     */
    public static ExplosionGridMode gridMode() {
        return GRID_MODE;
    }

    /** One of {@link #KEEP_AIR}, {@link #SKIP_AND_COUNT_AIR} and {@link #SKIP_AIR}; requires {@link #gridMode()} to be {@link ExplosionGridMode#LITHIUM}. */
    public static int airMode(ServerExplosion explosion) {
        return (byte) SKIP_AIR_BLOCKS.get(explosion);
    }

    private record Lookup(VarHandle skipAirBlocks, ExplosionGridMode gridMode) {
    }

    private static Lookup lookup() {
        Class<?> lithiumExplosion;
        try {
            lithiumExplosion = Class.forName(LITHIUM_EXPLOSION, false, ServerExplosion.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            return new Lookup(null, ExplosionGridMode.VANILLA);
        }
        if (!lithiumExplosion.isAssignableFrom(ServerExplosion.class)) {
            PanyaaaExtension.LOGGER.info("Lithium's world.explosions.block_raycast is disabled; the explosion grid reproduces vanilla");
            return new Lookup(null, ExplosionGridMode.VANILLA);
        }
        try {
            Field field = ServerExplosion.class.getDeclaredField("skipAirBlocks");
            if (field.getType() != byte.class) {
                throw new NoSuchFieldException("skipAirBlocks is " + field.getType());
            }
            VarHandle handle = MethodHandles.privateLookupIn(ServerExplosion.class, MethodHandles.lookup()).unreflectVarHandle(field);
            return new Lookup(handle, ExplosionGridMode.LITHIUM);
        } catch (ReflectiveOperationException e) {
            PanyaaaExtension.LOGGER.warn("Unsupported Lithium explosion internals ({}); the explosion part of parityOptimizations stays off", e.toString());
            return new Lookup(null, null);
        }
    }
}
