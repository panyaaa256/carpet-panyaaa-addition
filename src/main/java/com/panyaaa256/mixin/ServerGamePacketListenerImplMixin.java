package com.panyaaa256.mixin;

import com.panyaaa256.utils.HandRestock;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs the restock check immediately after each item use is processed.
 *
 * <p>Both handlers begin with {@code PacketUtils.ensureRunningOnSameThread}, which throws on the
 * netty thread, so anything past that point -- including these injections -- only executes on the
 * server thread.
 *
 * <p>{@code RETURN} rather than {@code TAIL}: {@code TAIL} injects before the final return
 * instruction only, which would miss the early-return paths (reach checks, spectator, and so on).
 * Firing on those paths as well is harmless because the check is cheap and idempotent.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {

    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleUseItemOn", at = @At("RETURN"))
    private void panyaaa$restockAfterUseOn(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
        HandRestock.afterUse(this.player, packet.getHand());
    }

    @Inject(method = "handleUseItem", at = @At("RETURN"))
    private void panyaaa$restockAfterUse(ServerboundUseItemPacket packet, CallbackInfo ci) {
        HandRestock.afterUse(this.player, packet.getHand());
    }
}
