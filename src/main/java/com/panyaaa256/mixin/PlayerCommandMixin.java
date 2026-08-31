package com.panyaaa256.mixin;

import carpet.commands.PlayerCommand;
import carpet.utils.Messenger;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.panyaaa256.PanyaaaSetting;
import com.panyaaa256.utils.FakePlayerGameModes;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameModeArgument;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

@Mixin(value = PlayerCommand.class, remap = false)
public abstract class PlayerCommandMixin {

    @Inject(method = "getPlayerSuggestions", at = @At("HEAD"), cancellable = true)
    private static void panyaaa$removeDefaultNames(CommandSourceStack source, CallbackInfoReturnable<Collection<String>> cir) {
        if (PanyaaaSetting.suggestDefaultFakePlayerNames) {
            return;
        }
        Set<String> players = new LinkedHashSet<>(source.getOnlinePlayerNames());
        cir.setReturnValue(players);
    }

    @ModifyArg(
            method = "register",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/commands/Commands;hasPermission(Lnet/minecraft/server/permissions/PermissionCheck;)Lnet/minecraft/server/permissions/PermissionProviderCheck;"
            ),
            require = 2
    )
    private static PermissionCheck panyaaa$openSpawnInNode(PermissionCheck original) {
        return FakePlayerGameModes.gate(original);
    }

    @Redirect(
            method = "register",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/commands/Commands;argument(Ljava/lang/String;Lcom/mojang/brigadier/arguments/ArgumentType;)Lcom/mojang/brigadier/builder/RequiredArgumentBuilder;"
            )
    )
    private static <T> RequiredArgumentBuilder<CommandSourceStack, T> panyaaa$filterGameModeSuggestions(String name, ArgumentType<T> type) {
        RequiredArgumentBuilder<CommandSourceStack, T> builder = Commands.argument(name, type);
        if (type instanceof GameModeArgument) {
            builder.suggests((context, suggestions) -> FakePlayerGameModes.suggest(context.getSource(), suggestions));
        }
        return builder;
    }

    @Inject(method = "spawn", at = @At("HEAD"), cancellable = true)
    private static void panyaaa$restrictSpawnGameMode(CommandContext<CommandSourceStack> context, CallbackInfoReturnable<Integer> cir)
            throws CommandSyntaxException {
        GameType mode;
        try {
            mode = GameModeArgument.getGameMode(context, "gamemode");
        } catch (IllegalArgumentException notPresent) {
            return;
        }
        CommandSourceStack source = context.getSource();
        if (!FakePlayerGameModes.isAllowed(source, mode)) {
            Messenger.m(source, "r You are not allowed to spawn a player in " + mode.getName());
            cir.setReturnValue(0);
        }
    }
}
