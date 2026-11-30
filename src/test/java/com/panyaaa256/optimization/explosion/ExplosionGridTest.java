package com.panyaaa256.optimization.explosion;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExplosionGridTest {

    private static final ExplosionDamageCalculator CALCULATOR = new ExplosionDamageCalculator();
    private static FakeWorld world;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        world = FakeWorld.random(42L);
    }

    @Test
    void vanillaModeMatchesVanillaExactly() {
        RandomSource centers = RandomSource.create(1L);
        float[] radii = {1.0F, 3.0F, 4.0F, 4.0F, 4.0F, 6.0F, 8.0F};
        int compared = 0;
        for (int i = 0; i < 400; i++) {
            Vec3 center = randomCenter(centers);
            float radius = radii[i % radii.length];
            long seed = centers.nextLong();

            RandomSource gridRandom = RandomSource.create(seed);
            ExplosionGrid.Result grid = ExplosionGrid.calculate(null, world, world, CALCULATOR, center, radius, gridRandom,
                    ExplosionGridMode.VANILLA, LithiumExplosionCompat.KEEP_AIR);
            RandomSource referenceRandom = RandomSource.create(seed);
            List<BlockPos> reference = VanillaExplosionReference.calculate(null, world, CALCULATOR, center, radius, referenceRandom);

            String where = "center=" + center + " radius=" + radius;
            assertEquals(reference, grid.positions(), where);
            assertEquals(0, grid.uncountedAir(), where);
            assertEquals(referenceRandom.nextLong(), gridRandom.nextLong(), "random use " + where);
            compared += reference.size();
        }
        assertTrue(compared > 100_000, "only " + compared + " positions compared");
    }

    @Test
    void vanillaModeStopsAtTheWorldHeightLikeVanilla() {
        for (Vec3 center : List.of(new Vec3(3.5, FakeWorld.MIN_Y + 0.5, 3.5), new Vec3(-7.2, FakeWorld.MAX_Y - 0.3, 5.9))) {
            RandomSource gridRandom = RandomSource.create(7L);
            ExplosionGrid.Result grid = ExplosionGrid.calculate(null, world, world, CALCULATOR, center, 4.0F, gridRandom,
                    ExplosionGridMode.VANILLA, LithiumExplosionCompat.KEEP_AIR);
            List<BlockPos> reference = VanillaExplosionReference.calculate(null, world, CALCULATOR, center, 4.0F, RandomSource.create(7L));
            assertEquals(reference, grid.positions(), "center=" + center);
        }
    }

    @Test
    void lithiumModeSkipsAirWithoutChangingTheSolidBlocks() {
        RandomSource centers = RandomSource.create(2L);
        for (int i = 0; i < 200; i++) {
            Vec3 center = randomCenter(centers);
            long seed = centers.nextLong();
            ExplosionGrid.Result keep = ExplosionGrid.calculate(null, world, world, CALCULATOR, center, 4.0F, RandomSource.create(seed),
                    ExplosionGridMode.LITHIUM, LithiumExplosionCompat.KEEP_AIR);
            ExplosionGrid.Result counted = ExplosionGrid.calculate(null, world, world, CALCULATOR, center, 4.0F, RandomSource.create(seed),
                    ExplosionGridMode.LITHIUM, LithiumExplosionCompat.SKIP_AND_COUNT_AIR);
            ExplosionGrid.Result skipped = ExplosionGrid.calculate(null, world, world, CALCULATOR, center, 4.0F, RandomSource.create(seed),
                    ExplosionGridMode.LITHIUM, LithiumExplosionCompat.SKIP_AIR);

            Set<BlockPos> solid = new HashSet<>();
            int air = 0;
            for (BlockPos pos : keep.positions()) {
                if (world.getBlockState(pos).isAir()) {
                    air++;
                } else {
                    solid.add(pos);
                }
            }
            String where = "center=" + center;
            assertEquals(solid, new HashSet<>(counted.positions()), where);
            assertEquals(counted.positions(), skipped.positions(), where);
            assertEquals(air, counted.uncountedAir(), where);
            assertEquals(0, skipped.uncountedAir(), where);
            assertFalse(counted.positions().stream().anyMatch(pos -> world.getBlockState(pos).isAir()), where);
        }
    }

    @Test
    void lithiumModeIsCloseToVanilla() {
        // Lithium steps by 0.3 instead of 0.3F, so the two may differ on rare grazing rays, but not by much.
        RandomSource centers = RandomSource.create(3L);
        int total = 0;
        int differing = 0;
        for (int i = 0; i < 200; i++) {
            Vec3 center = randomCenter(centers);
            long seed = centers.nextLong();
            Set<BlockPos> lithium = new HashSet<>(ExplosionGrid.calculate(null, world, world, CALCULATOR, center, 4.0F,
                    RandomSource.create(seed), ExplosionGridMode.LITHIUM, LithiumExplosionCompat.KEEP_AIR).positions());
            Set<BlockPos> vanilla = new HashSet<>(VanillaExplosionReference.calculate(null, world, CALCULATOR, center, 4.0F,
                    RandomSource.create(seed)));
            total += vanilla.size();
            Set<BlockPos> symmetric = new HashSet<>(lithium);
            symmetric.addAll(vanilla);
            Set<BlockPos> common = new HashSet<>(lithium);
            common.retainAll(vanilla);
            differing += symmetric.size() - common.size();
        }
        System.out.println("lithium vs vanilla: " + differing + " of " + total + " positions differ");
        assertTrue(total > 50_000, "only " + total + " positions compared");
        assertTrue(differing * 1000 < total, differing + " of " + total + " positions differ");
    }

    private static Vec3 randomCenter(RandomSource random) {
        return new Vec3(random.nextDouble() * 40 - 20, random.nextDouble() * 40 - 20, random.nextDouble() * 40 - 20);
    }

    /**
     * A world from {@code MIN_Y} to {@code MAX_Y} with random blocks around the origin and empty sections elsewhere,
     * read like {@code Level} and {@code LevelChunk} read it.
     */
    private static final class FakeWorld implements BlockGetter, ExplosionGrid.SectionLookup {
        static final int MIN_Y = -64;
        static final int HEIGHT = 384;
        static final int MAX_Y = MIN_Y + HEIGHT - 1;

        private final Long2ObjectOpenHashMap<LevelChunkSection> sections = new Long2ObjectOpenHashMap<>();
        private final Strategy<BlockState> strategy = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);

        static FakeWorld random(long seed) {
            FakeWorld world = new FakeWorld();
            RandomSource random = RandomSource.create(seed);
            BlockState[] palette = {
                    Blocks.STONE.defaultBlockState(), Blocks.OBSIDIAN.defaultBlockState(), Blocks.WATER.defaultBlockState(),
                    Blocks.LAVA.defaultBlockState(), Blocks.GLASS.defaultBlockState(), Blocks.CAVE_AIR.defaultBlockState(),
                    Blocks.DIRT.defaultBlockState(), Blocks.TNT.defaultBlockState(), Blocks.NETHERRACK.defaultBlockState(),
            };
            // Dense noise near the origin, a sparse shell around it, and blocks against the bottom and top of the world.
            for (int x = -32; x < 32; x++) {
                for (int z = -32; z < 32; z++) {
                    for (int y = -32; y < 32; y++) {
                        float chance = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) < 16 ? 0.35F : 0.05F;
                        if (random.nextFloat() < chance) {
                            world.set(x, y, z, palette[random.nextInt(palette.length)]);
                        }
                    }
                    for (int y = MIN_Y; y < MIN_Y + 4; y++) {
                        world.set(x, y, z, palette[random.nextInt(palette.length)]);
                    }
                    if (random.nextFloat() < 0.3F) {
                        world.set(x, MAX_Y, z, palette[random.nextInt(palette.length)]);
                    }
                }
            }
            return world;
        }

        private void set(int x, int y, int z, BlockState state) {
            long key = SectionPos.asLong(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(y), SectionPos.blockToSectionCoord(z));
            this.sections.computeIfAbsent(key, k -> new LevelChunkSection(new PalettedContainer<>(Blocks.AIR.defaultBlockState(), this.strategy), null))
                    .setBlockState(x & 15, y & 15, z & 15, state, false);
        }

        @Override
        public LevelChunkSection get(int sectionX, int sectionY, int sectionZ) {
            return this.sections.computeIfAbsent(SectionPos.asLong(sectionX, sectionY, sectionZ),
                    k -> new LevelChunkSection(new PalettedContainer<>(Blocks.AIR.defaultBlockState(), this.strategy), null));
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            if (this.isOutsideBuildHeight(pos.getY())) {
                return Blocks.VOID_AIR.defaultBlockState();
            }
            LevelChunkSection section = this.sections.get(SectionPos.asLong(pos));
            return section == null || section.hasOnlyAir() ? Blocks.AIR.defaultBlockState() : section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return this.getBlockState(pos).getFluidState();
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public int getMinY() {
            return MIN_Y;
        }
    }
}
