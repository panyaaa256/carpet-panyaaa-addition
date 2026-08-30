package com.panyaaa256.mixin;

import carpet.commands.PlayerCommand;
import com.panyaaa256.PanyaaaSetting;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

@Mixin(value = PlayerCommand.class, remap = false)
public abstract class PlayerCommandMixin {

    @Inject(method = "getPlayerSuggestions", at = @At("HEAD"), cancellable = true)
    private static void panyaaa$removeDefaultNames(
            CommandSourceStack source, CallbackInfoReturnable<Collection<String>> cir) {
        if (PanyaaaSetting.suggestDefaultFakePlayerNames) {
            return;
        }
        Set<String> players = new LinkedHashSet<>(source.getOnlinePlayerNames());
        cir.setReturnValue(players);
    }
}