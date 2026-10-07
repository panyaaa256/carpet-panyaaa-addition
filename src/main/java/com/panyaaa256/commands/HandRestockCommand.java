package com.panyaaa256.commands;

import carpet.utils.Translations;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.panyaaa256.PanyaaaSetting;
import com.panyaaa256.utils.HandRestock;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /handrestock [on|off]} -- per-player opt-in for {@link HandRestock}.
 *
 * <p>No permission level required: this only affects the caller's own inventory behaviour, and the
 * server-wide gate is the {@code serverSideHandRestock} rule.
 */
public class HandRestockCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("handrestock")
                .requires(stack -> PanyaaaSetting.serverSideHandRestock)
                .executes(HandRestockCommand::get)
                .then(Commands.literal("on")
                        .executes(ctx -> set(ctx, true)))
                .then(Commands.literal("off")
                        .executes(ctx -> set(ctx, false))));
    }

    private static int set(CommandContext<CommandSourceStack> ctx, boolean enabled) throws CommandSyntaxException {

        ServerPlayer player = ctx.getSource().getPlayerOrException();
        HandRestock.setEnabled(player, enabled);

        String key = enabled ? "panyaaa.commands.handrestock.on" : "panyaaa.commands.handrestock.off";
        ctx.getSource().sendSuccess(() -> Component.literal(Translations.tr(key)), false);

        return Command.SINGLE_SUCCESS;
    }

    private static int get(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {

        ServerPlayer player = ctx.getSource().getPlayerOrException();
        boolean enabled = HandRestock.isEnabled(player);

        String key = enabled ? "panyaaa.commands.handrestock.status.on" : "panyaaa.commands.handrestock.status.off";
        ctx.getSource().sendSuccess(() -> Component.literal(Translations.tr(key)), false);

        return Command.SINGLE_SUCCESS;
    }
}
