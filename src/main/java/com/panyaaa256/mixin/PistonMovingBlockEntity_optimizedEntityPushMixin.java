package com.panyaaa256.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.panyaaa256.optimization.ParityOptimizations;
import com.panyaaa256.optimization.piston.EntitySections;
import com.panyaaa256.optimization.selfcheck.Mismatch;
import com.panyaaa256.optimization.selfcheck.SelfCheck;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The {@code piston-entity-push} part of {@code parityOptimizations}: a moving block searches for entities to push (and, if sticky, to carry) every
 * tick. When no entity section near the moving block holds an entity, the search can only come back empty. Stays off
 * with Lithium's {@code entity.fast_retrieval}; see {@link EntitySections}.
 */
@Mixin(PistonMovingBlockEntity.class)
public abstract class PistonMovingBlockEntity_optimizedEntityPushMixin {

    @Unique
    private static final SelfCheck.Comparison PANYAAA$CHECK = SelfCheck.comparison("piston-entity-push/skip:actual");

    @WrapOperation(
            method = "moveCollidedEntities",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;")
    )
    private static List<Entity> panyaaa$skipCollidedSearch(Level level, Entity except, AABB box, Operation<List<Entity>> original) {
        if (ParityOptimizations.pistonEntityPush() && EntitySections.WORTH_CHECKING && EntitySections.certainlyEmpty(level, box)) {
            return SelfCheck.enabled() ? panyaaa$check(original.call(level, except, box), box) : new ArrayList<>();
        }
        return original.call(level, except, box);
    }

    @WrapOperation(
            method = "moveStuckEntities",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;")
    )
    private static List<Entity> panyaaa$skipStuckSearch(Level level, Entity except, AABB box, Predicate<? super Entity> selector,
                                                        Operation<List<Entity>> original) {
        if (ParityOptimizations.pistonEntityPush() && EntitySections.WORTH_CHECKING && EntitySections.certainlyEmpty(level, box)) {
            return SelfCheck.enabled() ? panyaaa$check(original.call(level, except, box, selector), box) : new ArrayList<>();
        }
        return original.call(level, except, box, selector);
    }

    /** With the self-check on, the search still runs; its result must be as empty as the skipped one. */
    @Unique
    private static List<Entity> panyaaa$check(List<Entity> actual, AABB box) {
        if (actual.isEmpty()) {
            PANYAAA$CHECK.match();
        } else {
            PANYAAA$CHECK.record(Mismatch.SET, () -> "box " + box + " found " + actual);
        }
        return actual;
    }
}
