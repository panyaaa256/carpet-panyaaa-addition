package com.panyaaa256.mixin;

import carpet.CarpetSettings;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.panyaaa256.PanyaaaSetting;
import com.panyaaa256.optimization.explosion.ExplosionGrid;
import com.panyaaa256.optimization.explosion.ExplosionGridMode;
import com.panyaaa256.optimization.explosion.ExplosionSelfCheck;
import com.panyaaa256.optimization.explosion.LithiumExplosionCompat;
import com.panyaaa256.optimization.selfcheck.SelfCheck;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * {@code optimizedExplosionGrid}. Priority 950 puts the HEAD injection after TIS's {@code optimizedTNTHighPriority}
 * (900) and before Lithium and Carpet (1000), so an earlier optimization keeps precedence and Lithium's own
 * block raycast (a RETURN injection) is skipped when the grid answers.
 */
@Mixin(value = ServerExplosion.class, priority = 950)
public abstract class ServerExplosion_optimizedGridMixin {

    @Shadow
    @Final
    private ServerLevel level;
    @Shadow
    @Final
    private Vec3 center;
    @Shadow
    @Final
    private float radius;
    @Shadow
    @Final
    private ExplosionDamageCalculator damageCalculator;

    /** Air blocks Lithium would count in {@code explode()} without listing them; Lithium cannot see them here. */
    @Unique
    private int panyaaa$uncountedAir;
    @Unique
    private ExplosionSelfCheck panyaaa$selfCheck;

    @Inject(method = "calculateExplodedPositions", at = @At("HEAD"), cancellable = true)
    private void panyaaa$calculateWithGrid(CallbackInfoReturnable<List<BlockPos>> cir) {
        ExplosionGridMode mode = PanyaaaSetting.optimizedExplosionGrid;
        // With the self-check on, the original runs and explode() compares it with the grid instead.
        if (mode == ExplosionGridMode.FALSE || SelfCheck.enabled() || !this.panyaaa$gridApplies()) {
            return;
        }
        ServerExplosion self = (ServerExplosion) (Object) this;
        int airMode = LithiumExplosionCompat.KEEP_AIR;
        if (mode == ExplosionGridMode.LITHIUM) {
            if (LithiumExplosionCompat.available()) {
                airMode = LithiumExplosionCompat.airMode(self);
            } else {
                mode = ExplosionGridMode.VANILLA;
            }
        }
        ExplosionGrid.Result result = ExplosionGrid.calculate(self, this.level, ExplosionGrid.SectionLookup.of(this.level),
                this.damageCalculator, this.center, this.radius, this.level.getRandom(), mode, airMode);
        if (result != null) {
            this.panyaaa$uncountedAir = result.uncountedAir();
            cir.setReturnValue(result.positions());
        }
    }

    @WrapOperation(
            method = "explode",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/ServerExplosion;calculateExplodedPositions()Ljava/util/List;")
    )
    private List<BlockPos> panyaaa$selfCheck(ServerExplosion self, Operation<List<BlockPos>> original) {
        if (PanyaaaSetting.optimizedExplosionGrid == ExplosionGridMode.FALSE || !SelfCheck.enabled() || !this.panyaaa$gridApplies()) {
            return original.call(self);
        }
        ExplosionSelfCheck check = ExplosionSelfCheck.run(self, this.level, this.damageCalculator, this.center, this.radius,
                () -> original.call(self));
        if (check == null) {
            return original.call(self);
        }
        this.panyaaa$selfCheck = check;
        return check.positions();
    }

    /** Lithium replaces the count with its own, which is wrong when the grid answered; add the air it missed. */
    @ModifyReturnValue(method = "explode", at = @At("RETURN"))
    private int panyaaa$fixCount(int original) {
        if (this.panyaaa$selfCheck != null) {
            this.panyaaa$selfCheck.finish(original);
            this.panyaaa$selfCheck = null;
        }
        int count = original + this.panyaaa$uncountedAir;
        this.panyaaa$uncountedAir = 0;
        return count;
    }

    /** Carpet's optimizedTNT and explosionNoBlockDamage take over the computation, so the grid stays out of the way. */
    @Unique
    private boolean panyaaa$gridApplies() {
        return !CarpetSettings.optimizedTNT && !CarpetSettings.explosionNoBlockDamage
                && ExplosionGrid.supports(this.level, this.damageCalculator, this.center, this.radius);
    }
}
