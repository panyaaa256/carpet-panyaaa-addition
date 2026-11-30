package com.panyaaa256.commands;

import carpet.utils.Translations;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.panyaaa256.optimization.selfcheck.SelfCheck;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * {@code /panyaaa selfcheck [reset]}: shows or clears the counters of {@link SelfCheck}. Registered only when the
 * self-check is on, so players never see it otherwise.
 */
public class PanyaaaCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (!SelfCheck.enabled()) {
            return;
        }
        dispatcher.register(Commands.literal("panyaaa")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("selfcheck")
                        .executes(PanyaaaCommand::showSelfCheck)
                        .then(Commands.literal("reset")
                                .executes(PanyaaaCommand::resetSelfCheck))));
    }

    private static int showSelfCheck(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        List<String> lines = SelfCheck.summary();
        if (lines.isEmpty()) {
            source.sendSuccess(() -> Component.literal(Translations.tr("panyaaa.commands.selfcheck.empty")), false);
            return 0;
        }
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return lines.size();
    }

    private static int resetSelfCheck(CommandContext<CommandSourceStack> ctx) {
        SelfCheck.reset();
        ctx.getSource().sendSuccess(() -> Component.literal(Translations.tr("panyaaa.commands.selfcheck.reset")), true);
        return Command.SINGLE_SUCCESS;
    }
}
