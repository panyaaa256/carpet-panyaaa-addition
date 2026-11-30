package com.panyaaa256.optimization.explosion;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Vanilla's {@code ServerExplosion.calculateExplodedPositions} copied as is, for the self-check only: with Lithium
 * installed the real vanilla code never runs, so this is what the vanilla mode is compared against.
 */
public final class VanillaExplosionReference {

    private VanillaExplosionReference() {
    }

    public static List<BlockPos> calculate(Explosion explosion, BlockGetter level, ExplosionDamageCalculator damageCalculator,
                                           Vec3 center, float radius, RandomSource random) {
        Set<BlockPos> toBlowSet = new HashSet<>();

        for (int xx = 0; xx < 16; xx++) {
            for (int yy = 0; yy < 16; yy++) {
                for (int zz = 0; zz < 16; zz++) {
                    if (xx == 0 || xx == 15 || yy == 0 || yy == 15 || zz == 0 || zz == 15) {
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
                            BlockPos pos = BlockPos.containing(xp, yp, zp);
                            BlockState block = level.getBlockState(pos);
                            FluidState fluid = level.getFluidState(pos);
                            if (!isInWorldBounds(level, pos)) {
                                break;
                            }

                            Optional<Float> resistance = damageCalculator.getBlockExplosionResistance(explosion, level, pos, block, fluid);
                            if (resistance.isPresent()) {
                                remainingPower -= (resistance.get() + 0.3F) * 0.3F;
                            }

                            if (remainingPower > 0.0F && damageCalculator.shouldBlockExplode(explosion, level, pos, block, remainingPower)) {
                                toBlowSet.add(pos);
                            }

                            xp += xd * 0.3F;
                            yp += yd * 0.3F;
                            zp += zd * 0.3F;
                            remainingPower -= 0.22500001F;
                        }
                    }
                }
            }
        }

        return new ObjectArrayList<>(toBlowSet);
    }

    /** {@code Level.isInWorldBounds}. */
    private static boolean isInWorldBounds(BlockGetter level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos.getY())
                && pos.getX() >= -30000000 && pos.getZ() >= -30000000 && pos.getX() < 30000000 && pos.getZ() < 30000000;
    }
}
