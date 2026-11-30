package com.panyaaa256.optimization.explosion;

import com.panyaaa256.PanyaaaExtension;
import com.panyaaa256.mixin.LegacyRandomSourceAccessor;
import com.panyaaa256.optimization.selfcheck.PositionResult;
import com.panyaaa256.optimization.selfcheck.SelfCheck;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * The explosion part of {@code parityOptimizations selfcheck}. Before the original {@code calculateExplodedPositions}
 * runs, the grid is computed in the mode the game would use, from the same random seed, which is restored
 * afterwards, so the original consumes exactly the random numbers it would have without the check. The comparison
 * ({@value #GRID}) is recorded once {@code explode()} returns, because Lithium's count is only known then.
 */
public final class ExplosionSelfCheck {

    public static final String GRID = "explosion/grid:actual";

    private static boolean warnedRandom;

    private final Vec3 center;
    private final float radius;
    private final List<BlockPos> positions;
    private final PositionResult grid;
    private final PositionResult actual;

    private ExplosionSelfCheck(Vec3 center, float radius, List<BlockPos> positions, PositionResult grid, PositionResult actual) {
        this.center = center;
        this.radius = radius;
        this.positions = positions;
        this.grid = grid;
        this.actual = actual;
    }

    /**
     * Computes the grid and then runs {@code original}, whose list {@link #positions()} returns.
     *
     * @return the pending comparison to {@link #finish} with the count {@code explode()} returns, or null without
     *         running {@code original} when the level's random source cannot be rewound or the grid is busy
     */
    public static ExplosionSelfCheck run(ServerExplosion explosion, ServerLevel level, ExplosionDamageCalculator calculator,
                                         Vec3 center, float radius, ExplosionGridMode mode, int airMode,
                                         Supplier<List<BlockPos>> original) {
        RandomSource random = level.getRandom();
        if (!(random instanceof LegacyRandomSourceAccessor rewindable)) {
            if (!warnedRandom) {
                warnedRandom = true;
                PanyaaaExtension.LOGGER.warn("[selfcheck] explosion check skipped: level random is {}, not LegacyRandomSource", random.getClass().getName());
            }
            return null;
        }
        AtomicLong seed = rewindable.panyaaa$getSeed();
        long start = seed.get();
        ExplosionGrid.Result result = ExplosionGrid.calculate(explosion, level, ExplosionGrid.SectionLookup.of(level), calculator,
                center, radius, random, mode, airMode);
        seed.set(start);
        if (result == null) {
            return null;
        }
        PositionResult grid = summarize(level, result.positions(), result.positions().size() + result.uncountedAir());

        List<BlockPos> actualList = original.get();
        PositionResult actual = summarize(level, actualList, PositionResult.UNKNOWN_COUNT);
        return new ExplosionSelfCheck(center, radius, actualList, grid, actual);
    }

    /** The list the original {@code calculateExplodedPositions} returned, which the game goes on with. */
    public List<BlockPos> positions() {
        return this.positions;
    }

    /** Records the comparison, now that {@code explode()} returned {@code actualCount}. */
    public void finish(int actualCount) {
        PositionResult actualWithCount = this.actual.withCount(actualCount);
        SelfCheck.record(GRID, PositionResult.compare(this.grid, actualWithCount), () -> this.describe(this.grid, actualWithCount));
    }

    private String describe(PositionResult a, PositionResult b) {
        StringBuilder text = new StringBuilder()
                .append("center=").append(this.center).append(" radius=").append(this.radius)
                .append(" left=").append(a).append(" right=").append(b);
        int n = Math.min(a.solid().length, b.solid().length);
        for (int i = 0; i < n; i++) {
            if (a.solid()[i] != b.solid()[i]) {
                text.append(" first difference at #").append(i).append(": ")
                        .append(BlockPos.of(a.solid()[i]).toShortString()).append(" vs ")
                        .append(BlockPos.of(b.solid()[i]).toShortString());
                break;
            }
        }
        return text.toString();
    }

    private static PositionResult summarize(ServerLevel level, List<BlockPos> positions, int count) {
        LongArrayList solid = new LongArrayList(positions.size());
        int air = 0;
        for (BlockPos pos : positions) {
            if (level.getBlockState(pos).isAir()) {
                air++;
            } else {
                solid.add(pos.asLong());
            }
        }
        return new PositionResult(solid.toLongArray(), air, count);
    }
}
