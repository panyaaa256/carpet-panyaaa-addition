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
 * The explosion part of {@code optimizedRulesSelfCheck}. Before the original {@code calculateExplodedPositions}
 * runs, the grid (both modes) and the vanilla reference are computed from the same random seed, which is restored
 * after each, so the original consumes exactly the random numbers it would have without the check. The comparisons
 * are recorded once {@code explode()} returns, because Lithium's count is only known then.
 *
 * <ul>
 *   <li>{@value #GRID_LITHIUM}: the lithium mode against the code that actually ran (Lithium when installed).</li>
 *   <li>{@value #GRID_VANILLA}: the vanilla mode against the vanilla reference.</li>
 *   <li>{@value #REFERENCE}: the vanilla reference against the code that actually ran, which measures how far
 *       Lithium itself is from vanilla.</li>
 * </ul>
 */
public final class ExplosionSelfCheck {

    public static final String GRID_LITHIUM = "explosion/grid-lithium:actual";
    public static final String GRID_VANILLA = "explosion/grid-vanilla:reference";
    public static final String REFERENCE = "explosion/reference:actual";

    private static boolean warnedRandom;

    private final Vec3 center;
    private final float radius;
    private final List<BlockPos> positions;
    private final PositionResult gridLithium;
    private final PositionResult gridVanilla;
    private final PositionResult reference;
    private final PositionResult actual;

    private ExplosionSelfCheck(Vec3 center, float radius, List<BlockPos> positions, PositionResult gridLithium,
                               PositionResult gridVanilla, PositionResult reference, PositionResult actual) {
        this.center = center;
        this.radius = radius;
        this.positions = positions;
        this.gridLithium = gridLithium;
        this.gridVanilla = gridVanilla;
        this.reference = reference;
        this.actual = actual;
    }

    /**
     * Computes every variant and then runs {@code original}, whose list {@link #positions()} returns.
     *
     * @return the pending comparisons to {@link #finish} with the count {@code explode()} returns, or null without
     *         running anything when the level's random source cannot be rewound
     */
    public static ExplosionSelfCheck run(ServerExplosion explosion, ServerLevel level, ExplosionDamageCalculator calculator,
                                         Vec3 center, float radius, Supplier<List<BlockPos>> original) {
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
        ExplosionGrid.SectionLookup sections = ExplosionGrid.SectionLookup.of(level);

        PositionResult gridLithium = null;
        if (LithiumExplosionCompat.available()) {
            int airMode = LithiumExplosionCompat.airMode(explosion);
            ExplosionGrid.Result lithium = ExplosionGrid.calculate(explosion, level, sections, calculator, center, radius, random, ExplosionGridMode.LITHIUM, airMode);
            seed.set(start);
            if (lithium != null) {
                gridLithium = summarize(level, lithium.positions(), lithium.positions().size() + lithium.uncountedAir());
            }
        }

        PositionResult gridVanilla = null;
        ExplosionGrid.Result vanilla = ExplosionGrid.calculate(explosion, level, sections, calculator, center, radius, random, ExplosionGridMode.VANILLA, LithiumExplosionCompat.KEEP_AIR);
        seed.set(start);
        if (vanilla != null) {
            gridVanilla = summarize(level, vanilla.positions(), vanilla.positions().size());
        }

        List<BlockPos> referenceList = VanillaExplosionReference.calculate(explosion, level, calculator, center, radius, random);
        seed.set(start);
        PositionResult reference = summarize(level, referenceList, referenceList.size());

        List<BlockPos> actualList = original.get();
        PositionResult actual = summarize(level, actualList, PositionResult.UNKNOWN_COUNT);
        return new ExplosionSelfCheck(center, radius, actualList, gridLithium, gridVanilla, reference, actual);
    }

    /** The list the original {@code calculateExplodedPositions} returned, which the game goes on with. */
    public List<BlockPos> positions() {
        return this.positions;
    }

    /** Records the comparisons, now that {@code explode()} returned {@code actualCount}. */
    public void finish(int actualCount) {
        PositionResult actualWithCount = this.actual.withCount(actualCount);
        if (this.gridLithium != null) {
            this.record(GRID_LITHIUM, this.gridLithium, actualWithCount);
        }
        if (this.gridVanilla != null) {
            this.record(GRID_VANILLA, this.gridVanilla, this.reference);
        }
        this.record(REFERENCE, this.reference, actualWithCount);
    }

    private void record(String comparison, PositionResult expected, PositionResult actual) {
        SelfCheck.record(comparison, PositionResult.compare(expected, actual), () -> this.describe(expected, actual));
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
