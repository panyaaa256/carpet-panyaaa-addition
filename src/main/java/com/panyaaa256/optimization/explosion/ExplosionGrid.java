package com.panyaaa256.optimization.explosion;

import com.panyaaa256.mixin.EntityBasedExplosionDamageCalculatorAccessor;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EntityBasedExplosionDamageCalculator;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Computes the blocks an explosion destroys with the same rays as vanilla or Lithium, but looks blocks up in a cube
 * of arrays indexed by the offset from the explosion instead of hash tables and {@code level.getChunk}.
 *
 * <ul>
 *   <li>Each block's resistance and whether it is air are read once per explosion and shared by every ray. This
 *       only changes the result if the damage calculator has side effects, so {@link #supports} accepts vanilla's
 *       pure calculators only. Their {@code shouldBlockExplode} always returns true, so it is not called at all;
 *       in the JFR it was the most expensive line of both this and Lithium's loop.</li>
 *   <li>Sections are cached in a 3×3×3 array, which covers the cube for explosions up to {@link #MAX_SIZE}, so
 *       chunks are looked up at most once per section.</li>
 *   <li>Everything known about a position is packed into one {@code long}, so a lookup touches one array that fits
 *       the L1 cache for a TNT explosion (17³ entries). The array is not cleared between explosions: an entry is
 *       valid only when its generation matches.</li>
 *   <li>The result list is built by inserting the positions, in the order each was first marked, into the same
 *       collection type the original uses, so the list order matches too.</li>
 * </ul>
 */
public final class ExplosionGrid {

    /** Largest cube edge handled; enough for a radius of about 8. Larger explosions use the original code. */
    public static final int MAX_SIZE = 32;

    private static final int VOLUME = MAX_SIZE * MAX_SIZE * MAX_SIZE;
    private static final int WORLD_LIMIT = 30_000_000;
    /** Strength lost per step, shared by vanilla and Lithium. */
    private static final float STEP_COST = 0.22500001F;
    private static final int GENERATION_SHIFT = 34;
    private static final long GENERATION_MASK = -1L << GENERATION_SHIFT;
    private static final int MAX_GENERATION = (1 << 30) - 1;
    private static final long MARKED = 1L << 33;
    private static final long AIR = 1L << 32;
    private static final long RESISTANCE_BITS = 0xFFFFFFFFL;
    private static final ThreadLocal<ExplosionGrid> INSTANCES = ThreadLocal.withInitial(ExplosionGrid::new);
    /** {@code Entity.getBlockExplosionResistance}. */
    private static final OverrideCheck RESISTANCE = OverrideCheck.of(Entity.class, float.class,
            Explosion.class, BlockGetter.class, BlockPos.class, BlockState.class, FluidState.class, float.class);
    /** {@code Entity.shouldBlockExplode}. */
    private static final OverrideCheck SHOULD_EXPLODE = OverrideCheck.of(Entity.class, boolean.class,
            Explosion.class, BlockGetter.class, BlockPos.class, BlockState.class, float.class);
    private static final ClassValue<Boolean> PURE_ENTITY = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return isPureEntity(type);
        }
    };

    /** Returns the section at these section coordinates; only asked for sections inside the world height. */
    @FunctionalInterface
    public interface SectionLookup {
        LevelChunkSection get(int sectionX, int sectionY, int sectionZ);

        /** Loads the chunk like {@code level.getBlockState} would. */
        static SectionLookup of(ServerLevel level) {
            return (sectionX, sectionY, sectionZ) ->
                    level.getChunk(sectionX, sectionZ).getSection(level.getSectionIndexFromSectionY(sectionY));
        }
    }

    /**
     * @param positions     the list {@code calculateExplodedPositions} returns
     * @param uncountedAir  air positions Lithium counts in {@code explode()} without listing them
     */
    public record Result(List<BlockPos> positions, int uncountedAir) {
    }

    /** Per position: generation (bits 63–34), marked (bit 33), air (bit 32) and the resistance's float bits. */
    private final long[] entries = new long[VOLUME];
    private final LongArrayList markedOrder = new LongArrayList();
    /** Positions outside the cube; only reachable if a resistance is negative, kept for safety. */
    private final LongOpenHashSet markedOutside = new LongOpenHashSet();
    private final LongOpenHashSet airOutside = new LongOpenHashSet();
    private final LevelChunkSection[] sections = new LevelChunkSection[27];
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    private int generation;
    /** {@link #generation} in place within an entry. */
    private long generationTag;
    private boolean busy;

    private Explosion explosion;
    private BlockGetter level;
    private SectionLookup lookup;
    private ExplosionDamageCalculator calculator;
    private int x0;
    private int y0;
    private int z0;
    private int size;
    private int minY;
    private int maxY;
    private int airCount;
    /** Whether the block {@link #resistanceAt} looked up last is air; kept apart so hits never touch a BlockState. */
    private boolean lastAir;

    private ExplosionGrid() {
    }

    /**
     * Whether the grid gives the same result as the original for this explosion. False for calculators with
     * custom behavior, explosions too large for the cube, debug worlds and the edge of the world.
     */
    public static boolean supports(ServerLevel level, ExplosionDamageCalculator calculator, Vec3 center, float radius) {
        if (level.isDebug() || !(radius > 0.0F) || !isPure(calculator)) {
            return false;
        }
        double reach = reach(radius);
        if (cubeSize(reach) > MAX_SIZE) {
            return false;
        }
        double limit = WORLD_LIMIT - MAX_SIZE - 16;
        return Math.abs(center.x) < limit && Math.abs(center.z) < limit;
    }

    /**
     * Runs the rays of {@code mode} and returns the result, or null when the grid is already in use on this thread.
     * Consumes the same random numbers as the original. Call {@link #supports} first: the calculator's
     * {@code shouldBlockExplode} is assumed to always return true, as it does for the calculators it accepts.
     *
     * @param level   passed to the damage calculator, and read for the rare positions outside the cube
     * @param airMode one of {@link LithiumExplosionCompat}'s air modes; ignored in vanilla mode
     */
    public static Result calculate(Explosion explosion, BlockGetter level, SectionLookup lookup, ExplosionDamageCalculator calculator,
                                   Vec3 center, float radius, RandomSource random, ExplosionGridMode mode, int airMode) {
        ExplosionGrid grid = INSTANCES.get();
        if (grid.busy) {
            return null;
        }
        grid.busy = true;
        try {
            grid.begin(explosion, level, lookup, calculator, center, radius);
            if (mode == ExplosionGridMode.LITHIUM) {
                return grid.collectLithium(center, radius, random, airMode);
            }
            return grid.collectVanilla(center, radius, random);
        } finally {
            grid.end();
            grid.busy = false;
        }
    }

    private static boolean isPure(ExplosionDamageCalculator calculator) {
        Class<?> type = calculator.getClass();
        if (type == ExplosionDamageCalculator.class) {
            return true;
        }
        if (type == EntityBasedExplosionDamageCalculator.class) {
            Entity source = ((EntityBasedExplosionDamageCalculatorAccessor) calculator).panyaaa$getSource();
            return PURE_ENTITY.get(source.getClass());
        }
        return false;
    }

    /** Whether an entity of {@code type} as the explosion's source leaves Entity's resistance and shouldBlockExplode as they are. */
    static boolean isPureEntity(Class<?> type) {
        return RESISTANCE.notOverriddenBy(type) && SHOULD_EXPLODE.notOverriddenBy(type);
    }

    /**
     * Upper bound of how far a ray travels on each axis: at most {@code radius × 1.3 / 0.225} steps of 0.3 blocks,
     * plus a block of margin for rounding.
     */
    private static double reach(float radius) {
        return radius * 1.3 / 0.225 * 0.3 + 1.0;
    }

    private static int cubeSize(double reach) {
        return Mth.floor(2.0 * reach) + 2;
    }

    private void begin(Explosion explosion, BlockGetter level, SectionLookup lookup, ExplosionDamageCalculator calculator,
                       Vec3 center, float radius) {
        this.explosion = explosion;
        this.level = level;
        this.lookup = lookup;
        this.calculator = calculator;
        double reach = reach(radius);
        this.size = cubeSize(reach);
        this.x0 = Mth.floor(center.x - reach);
        this.y0 = Mth.floor(center.y - reach);
        this.z0 = Mth.floor(center.z - reach);
        this.minY = level.getMinY();
        this.maxY = level.getMaxY();
        this.airCount = 0;
        if (++this.generation > MAX_GENERATION) {
            Arrays.fill(this.entries, 0L);
            this.generation = 1;
        }
        this.generationTag = (long) this.generation << GENERATION_SHIFT;
    }

    private void end() {
        this.explosion = null;
        this.level = null;
        this.lookup = null;
        this.calculator = null;
        this.markedOrder.clear();
        this.markedOutside.clear();
        this.airOutside.clear();
        Arrays.fill(this.sections, null);
    }

    /**
     * Lithium's {@code ServerExplosionMixin.collectBlocks}: the same rays, steps of {@code 0.3} in double precision,
     * repeated blocks on one ray skipped, and air left out of the list when Lithium skips it.
     */
    private Result collectLithium(Vec3 center, float radius, RandomSource random, int airMode) {
        for (int rayX = 0; rayX < 16; rayX++) {
            boolean xPlane = rayX == 0 || rayX == 15;
            double vecX = rayX / 15.0F * 2.0F - 1.0F;
            for (int rayY = 0; rayY < 16; rayY++) {
                boolean yPlane = rayY == 0 || rayY == 15;
                double vecY = rayY / 15.0F * 2.0F - 1.0F;
                int zIncrement = !xPlane && !yPlane ? 15 : 1;
                for (int rayZ = 0; rayZ < 16; rayZ += zIncrement) {
                    double vecZ = rayZ / 15.0F * 2.0F - 1.0F;
                    this.lithiumRay(center, radius, random, vecX, vecY, vecZ, airMode);
                }
            }
        }

        LongOpenHashSet ordered = new LongOpenHashSet(0);
        for (int i = 0; i < this.markedOrder.size(); i++) {
            ordered.add(this.markedOrder.getLong(i));
        }
        List<BlockPos> positions = new ObjectArrayList<>(ordered.size());
        LongIterator it = ordered.iterator();
        while (it.hasNext()) {
            positions.add(BlockPos.of(it.nextLong()));
        }
        return new Result(positions, airMode == LithiumExplosionCompat.SKIP_AND_COUNT_AIR ? this.airCount : 0);
    }

    private void lithiumRay(Vec3 center, float radius, RandomSource random, double vecX, double vecY, double vecZ, int airMode) {
        double dist = Math.sqrt(vecX * vecX + vecY * vecY + vecZ * vecZ);
        double normX = vecX / dist * 0.3;
        double normY = vecY / dist * 0.3;
        double normZ = vecZ / dist * 0.3;
        float strength = radius * (0.7F + random.nextFloat() * 0.6F);
        double stepX = center.x;
        double stepY = center.y;
        double stepZ = center.z;
        int prevX = Integer.MIN_VALUE;
        int prevY = Integer.MIN_VALUE;
        int prevZ = Integer.MIN_VALUE;
        float prevResistance = 0.0F;

        while (strength > 0.0F) {
            int blockX = Mth.floor(stepX);
            int blockY = Mth.floor(stepY);
            int blockZ = Mth.floor(stepZ);
            float resistance;
            if (prevX == blockX && prevY == blockY && prevZ == blockZ) {
                resistance = prevResistance;
            } else {
                if (this.outOfWorld(blockX, blockY, blockZ)) {
                    return;
                }
                int index = this.index(blockX, blockY, blockZ);
                resistance = this.resistanceAt(index, blockX, blockY, blockZ);
                float reducedStrength = strength - resistance;
                if (reducedStrength > 0.0F) {
                    if (airMode != LithiumExplosionCompat.KEEP_AIR && this.lastAir) {
                        if (airMode == LithiumExplosionCompat.SKIP_AND_COUNT_AIR) {
                            this.markAir(index, blockX, blockY, blockZ);
                        }
                    } else {
                        this.mark(index, blockX, blockY, blockZ);
                    }
                }
                prevX = blockX;
                prevY = blockY;
                prevZ = blockZ;
                prevResistance = resistance;
            }
            strength -= resistance;
            strength -= STEP_COST;
            stepX += normX;
            stepY += normY;
            stepZ += normZ;
        }
    }

    /**
     * Vanilla's {@code calculateExplodedPositions}: steps of {@code 0.3F} widened to double, every step checked
     * (including repeats of the same block) and air kept in the list.
     */
    private Result collectVanilla(Vec3 center, float radius, RandomSource random) {
        for (int xx = 0; xx < 16; xx++) {
            for (int yy = 0; yy < 16; yy++) {
                for (int zz = 0; zz < 16; zz++) {
                    if (xx == 0 || xx == 15 || yy == 0 || yy == 15 || zz == 0 || zz == 15) {
                        this.vanillaRay(center, radius, random, xx, yy, zz);
                    }
                }
            }
        }

        Set<BlockPos> ordered = new HashSet<>();
        for (int i = 0; i < this.markedOrder.size(); i++) {
            ordered.add(BlockPos.of(this.markedOrder.getLong(i)));
        }
        return new Result(new ObjectArrayList<>(ordered), 0);
    }

    private void vanillaRay(Vec3 center, float radius, RandomSource random, int xx, int yy, int zz) {
        double xd = xx / 15.0F * 2.0F - 1.0F;
        double yd = yy / 15.0F * 2.0F - 1.0F;
        double zd = zz / 15.0F * 2.0F - 1.0F;
        double d = Math.sqrt(xd * xd + yd * yd + zd * zd);
        xd /= d;
        yd /= d;
        zd /= d;
        float remainingPower = radius * (0.7F + random.nextFloat() * 0.6F);
        double xp = center.x;
        double yp = center.y;
        double zp = center.z;

        while (remainingPower > 0.0F) {
            int blockX = Mth.floor(xp);
            int blockY = Mth.floor(yp);
            int blockZ = Mth.floor(zp);
            if (this.outOfWorld(blockX, blockY, blockZ)) {
                break;
            }
            int index = this.index(blockX, blockY, blockZ);
            // An absent resistance is cached as 0, and subtracting 0.0F leaves the float unchanged.
            remainingPower -= this.resistanceAt(index, blockX, blockY, blockZ);
            if (remainingPower > 0.0F) {
                this.mark(index, blockX, blockY, blockZ);
            }
            xp += xd * 0.3F;
            yp += yd * 0.3F;
            zp += zd * 0.3F;
            remainingPower -= STEP_COST;
        }
    }

    private boolean outOfWorld(int x, int y, int z) {
        return y < this.minY || y > this.maxY || x < -WORLD_LIMIT || z < -WORLD_LIMIT || x >= WORLD_LIMIT || z >= WORLD_LIMIT;
    }

    /** Index in the cube, or -1 outside it. */
    private int index(int x, int y, int z) {
        int dx = x - this.x0;
        int dy = y - this.y0;
        int dz = z - this.z0;
        int s = this.size;
        if (dx < 0 || dy < 0 || dz < 0 || dx >= s || dy >= s || dz >= s) {
            return -1;
        }
        return (dx * s + dy) * s + dz;
    }

    /**
     * The resistance a ray loses on this block, {@code (resistance + 0.3F) * 0.3F} or 0 when the calculator returns
     * none, and whether it is air in {@link #lastAir}.
     */
    private float resistanceAt(int index, int x, int y, int z) {
        if (index >= 0) {
            long entry = this.entries[index];
            if ((entry & GENERATION_MASK) == this.generationTag) {
                this.lastAir = (entry & AIR) != 0;
                return Float.intBitsToFloat((int) entry);
            }
        }
        BlockState state = this.stateAt(index, x, y, z);
        Optional<Float> resistance = this.calculator.getBlockExplosionResistance(this.explosion, this.level, this.cursor.set(x, y, z), state, state.getFluidState());
        float total = resistance.isPresent() ? (resistance.get() + 0.3F) * 0.3F : 0.0F;
        boolean air = state.isAir();
        if (index >= 0) {
            this.entries[index] = this.generationTag | (air ? AIR : 0L) | (Float.floatToRawIntBits(total) & RESISTANCE_BITS);
        }
        this.lastAir = air;
        return total;
    }

    /** Same as {@code LevelChunk.getBlockState}, through the section cache. */
    private BlockState stateAt(int index, int x, int y, int z) {
        if (index < 0) {
            return this.level.getBlockState(this.cursor.set(x, y, z));
        }
        int cx = SectionPos.blockToSectionCoord(x) - SectionPos.blockToSectionCoord(this.x0);
        int cy = SectionPos.blockToSectionCoord(y) - SectionPos.blockToSectionCoord(this.y0);
        int cz = SectionPos.blockToSectionCoord(z) - SectionPos.blockToSectionCoord(this.z0);
        int sectionIndex = (cx * 3 + cy) * 3 + cz;
        LevelChunkSection section = this.sections[sectionIndex];
        if (section == null) {
            section = this.lookup.get(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(y), SectionPos.blockToSectionCoord(z));
            this.sections[sectionIndex] = section;
        }
        return section.hasOnlyAir() ? Blocks.AIR.defaultBlockState() : section.getBlockState(x & 15, y & 15, z & 15);
    }

    /** Adds a position to the result once. Only called right after {@link #resistanceAt} filled its entry. */
    private void mark(int index, int x, int y, int z) {
        long pos = BlockPos.asLong(x, y, z);
        if (index >= 0) {
            long entry = this.entries[index];
            if ((entry & MARKED) != 0) {
                return;
            }
            this.entries[index] = entry | MARKED;
        } else if (!this.markedOutside.add(pos)) {
            return;
        }
        this.markedOrder.add(pos);
    }

    /**
     * Counts a skipped air block once. Air is never {@link #mark marked} in the same mode, so the marked bit
     * doubles as the "already counted" flag. Only called right after {@link #resistanceAt} filled its entry.
     */
    private void markAir(int index, int x, int y, int z) {
        if (index >= 0) {
            long entry = this.entries[index];
            if ((entry & MARKED) != 0) {
                return;
            }
            this.entries[index] = entry | MARKED;
        } else if (!this.airOutside.add(BlockPos.asLong(x, y, z))) {
            return;
        }
        this.airCount++;
    }
}
