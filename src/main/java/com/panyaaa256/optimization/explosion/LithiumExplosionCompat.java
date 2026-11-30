package com.panyaaa256.optimization.explosion;

import com.panyaaa256.PanyaaaExtension;
//? if <26.1 {
/*import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;
*///?}
import net.minecraft.world.level.ServerExplosion;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
//? if <26.1 {
/*import java.lang.reflect.Method;
*///?}

/**
 * Reads the state Lithium's {@code world.explosions.block_raycast} keeps on each explosion, without depending on
 * Lithium at compile time.
 *
 * <p>Lithium's {@code skipAirBlocks} byte is 0 when air is collected like vanilla does, 1 when air is skipped but
 * counted for the {@code explode()} return value, and 2 when air is skipped and not counted (no player nearby).
 *
 * <p>Lithium for 1.21.11 (0.21) has neither {@code LithiumExplosion} nor {@code skipAirBlocks}. Its raycast collects
 * the same positions in the same order, and has only the first two of those modes, as the boolean
 * {@code explodeAirBlocks}. Its {@code explode()} count is every position the rays reached with strength left,
 * which with the pure calculators the grid accepts is the list plus the skipped air, the same as mode 1.
 */
public final class LithiumExplosionCompat {

    public static final int KEEP_AIR = 0;
    public static final int SKIP_AND_COUNT_AIR = 1;
    public static final int SKIP_AIR = 2;

    //? if >=26.1 {
    private static final String LITHIUM_EXPLOSION = "net.caffeinemc.mods.lithium.common.explosion.LithiumExplosion";
    //?} else {
    /*private static final String BLOCK_RAYCAST_MIXIN = "net.caffeinemc.mods.lithium.mixin.world.explosions.block_raycast.ServerExplosionMixin";
    *///?}

    /**
     * Lithium's {@code skipAirBlocks} (a {@code byte}; {@code explodeAirBlocks}, a {@code boolean}, before 26.1). Null
     * without Lithium's block raycast, and also when its internals have a shape this mod does not know.
     */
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
        //? if >=26.1 {
        return (byte) SKIP_AIR_BLOCKS.get(explosion);
        //?} else {
        /*return (boolean) SKIP_AIR_BLOCKS.get(explosion) ? KEEP_AIR : SKIP_AND_COUNT_AIR;
        *///?}
    }

    /**
     * What the {@code explode()} count misses when the grid answered instead of the original. Lithium's raycast did
     * not run then, so the air it would have counted without listing is missing. Before 26.1 Lithium counts nothing
     * else either, so the listed positions are missing as well.
     */
    public static int missedCount(ExplosionGrid.Result result) {
        //? if >=26.1 {
        return result.uncountedAir();
        //?} else {
        /*return GRID_MODE == ExplosionGridMode.LITHIUM ? result.positions().size() + result.uncountedAir() : result.uncountedAir();
        *///?}
    }

    private record Lookup(VarHandle skipAirBlocks, ExplosionGridMode gridMode) {
    }

    //? if >=26.1 {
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
    //?} else {
    /*private static Lookup lookup() {
        if (!FabricLoader.getInstance().isModLoaded("lithium")) {
            return new Lookup(null, ExplosionGridMode.VANILLA);
        }
        if (!blockRaycastApplied()) {
            PanyaaaExtension.LOGGER.info("Lithium's world.explosions.block_raycast is disabled; the explosion grid reproduces vanilla");
            return new Lookup(null, ExplosionGridMode.VANILLA);
        }
        try {
            Field field = ServerExplosion.class.getDeclaredField("explodeAirBlocks");
            if (field.getType() != boolean.class) {
                throw new NoSuchFieldException("explodeAirBlocks is " + field.getType());
            }
            VarHandle handle = MethodHandles.privateLookupIn(ServerExplosion.class, MethodHandles.lookup()).unreflectVarHandle(field);
            return new Lookup(handle, ExplosionGridMode.LITHIUM);
        } catch (ReflectiveOperationException e) {
            PanyaaaExtension.LOGGER.warn("Unsupported Lithium explosion internals ({}); the explosion part of parityOptimizations stays off", e.toString());
            return new Lookup(null, null);
        }
    }

    /^* Whether Lithium's block raycast mixin was merged into ServerExplosion, from the annotation Mixin leaves on merged methods. ^/
    private static boolean blockRaycastApplied() {
        for (Method method : ServerExplosion.class.getDeclaredMethods()) {
            MixinMerged merged = method.getAnnotation(MixinMerged.class);
            if (merged != null && merged.mixin().equals(BLOCK_RAYCAST_MIXIN)) {
                return true;
            }
        }
        return false;
    }
    *///?}
}
