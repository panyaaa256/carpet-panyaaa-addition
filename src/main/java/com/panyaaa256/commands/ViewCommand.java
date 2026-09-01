package com.panyaaa256.commands;

import carpet.CarpetServer;
import carpet.api.settings.InvalidRuleValueException;
import carpet.utils.CommandHelper;
import carpet.utils.Translations;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.panyaaa256.PanyaaaSetting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public class ViewCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("view")
                .requires(stack -> CommandHelper.canUseCommand(stack, PanyaaaSetting.commandView))
                .executes(ViewCommand::get)
                .then(Commands.argument("distance", IntegerArgumentType.integer(2, 32))
                        .executes(ViewCommand::set)));
    }

    private static int set(CommandContext<CommandSourceStack> ctx) {

        int distance = IntegerArgumentType.getInteger(ctx, "distance");

        try {
            CarpetServer.settingsManager.getCarpetRule("viewDistance")
                    .set(ctx.getSource(), String.valueOf(distance));
        } catch (InvalidRuleValueException e) {
            e.notifySource("viewDistance", ctx.getSource());
            return 0;
        }

        ctx.getSource().sendSuccess(() -> Component.literal(String.format(Translations.tr("panyaaa.commands.view.set"), distance)), true);

        return Command.SINGLE_SUCCESS;
    }

    private static int get(CommandContext<CommandSourceStack> ctx) {

        int distance = (int) CarpetServer.settingsManager.getCarpetRule("viewDistance").value();
        ctx.getSource().sendSuccess(() -> Component.literal(String.format(Translations.tr("panyaaa.commands.view.get"), distance)), false);

        return Command.SINGLE_SUCCESS;
    }
}
