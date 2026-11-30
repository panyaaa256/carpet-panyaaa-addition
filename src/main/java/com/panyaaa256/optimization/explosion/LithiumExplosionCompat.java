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

    private static final VarHandle SKIP_AIR_BLOCKS = findSkipAirBlocks();

    private LithiumExplosionCompat() {
    }

    /** Whether Lithium's block raycast is applied to {@link ServerExplosion} in the shape this mod reproduces. */
    public static boolean available() {
        return SKIP_AIR_BLOCKS != null;
    }

    /** One of {@link #KEEP_AIR}, {@link #SKIP_AND_COUNT_AIR} and {@link #SKIP_AIR}; requires {@link #available()}. */
    public static int airMode(ServerExplosion explosion) {
        return (byte) SKIP_AIR_BLOCKS.get(explosion);
    }

    private static VarHandle findSkipAirBlocks() {
        Class<?> lithiumExplosion;
        try {
            lithiumExplosion = Class.forName(LITHIUM_EXPLOSION, false, ServerExplosion.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            return null;
        }
        if (!lithiumExplosion.isAssignableFrom(ServerExplosion.class)) {
            PanyaaaExtension.LOGGER.info("Lithium's world.explosions.block_raycast is disabled; optimizedExplosionGrid lithium will run as vanilla");
            return null;
        }
        try {
            Field field = ServerExplosion.class.getDeclaredField("skipAirBlocks");
            if (field.getType() != byte.class) {
                throw new NoSuchFieldException("skipAirBlocks is " + field.getType());
            }
            return MethodHandles.privateLookupIn(ServerExplosion.class, MethodHandles.lookup()).unreflectVarHandle(field);
        } catch (ReflectiveOperationException e) {
            PanyaaaExtension.LOGGER.warn("Unsupported Lithium explosion internals ({}); optimizedExplosionGrid lithium will run as vanilla", e.toString());
            return null;
        }
    }
}
