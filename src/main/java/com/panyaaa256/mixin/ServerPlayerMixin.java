package com.panyaaa256.mixin;

import com.panyaaa256.utils.HandRestock;
import com.panyaaa256.utils.HandRestockAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Stores the per-player hand restock opt-in inside the player's own {@code playerdata} entry.
 *
 * <p>Keeping it here rather than in a side file means it is written by the same save that writes the
 * inventory it affects, so the two can never disagree, and a world copy or rollback carries the
 * setting with it. The key is only written when the flag is on, so players who never touch the
 * feature leave no trace in their data.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin implements HandRestockAccess {

    @Unique
    private boolean panyaaa$handRestock = false;

    @Override
    public boolean panyaaa$isHandRestockEnabled() {
        return this.panyaaa$handRestock;
    }

    @Override
    public void panyaaa$setHandRestockEnabled(boolean enabled) {
        this.panyaaa$handRestock = enabled;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void panyaaa$saveHandRestock(ValueOutput output, CallbackInfo ci) {
        if (this.panyaaa$handRestock) {
            output.putBoolean(HandRestock.SAVE_KEY, true);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void panyaaa$loadHandRestock(ValueInput input, CallbackInfo ci) {
        this.panyaaa$handRestock = input.getBooleanOr(HandRestock.SAVE_KEY, false);
    }

    /**
     * Respawning and returning from the End build a fresh {@code ServerPlayer} and copy state across
     * without going through the save format, so the flag has to be carried over explicitly.
     */
    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void panyaaa$carryHandRestock(ServerPlayer original, boolean keepEverything, CallbackInfo ci) {
        this.panyaaa$handRestock = ((HandRestockAccess) original).panyaaa$isHandRestockEnabled();
    }
}
