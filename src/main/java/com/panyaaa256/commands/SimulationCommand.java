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

public class SimulationCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("simulation")
                .requires(stack -> CommandHelper.canUseCommand(stack, PanyaaaSetting.commandSimulation))
                .executes(SimulationCommand::get)
                .then(Commands.argument("distance", IntegerArgumentType.integer(2, 32))
                        .executes(SimulationCommand::set)));
    }

    private static int set(CommandContext<CommandSourceStack> ctx) {

        int distance = IntegerArgumentType.getInteger(ctx, "distance");

        try {
            CarpetServer.settingsManager.getCarpetRule("simulationDistance")
                    .set(ctx.getSource(), String.valueOf(distance));
        } catch (InvalidRuleValueException e) {
            e.notifySource("simulationDistance", ctx.getSource());
            return 0;
        }

        ctx.getSource().sendSuccess(() -> Component.literal(String.format(Translations.tr("panyaaa.commands.simulation.set"), distance)), true);

        return Command.SINGLE_SUCCESS;
    }

    private static int get(CommandContext<CommandSourceStack> ctx) {

        int distance = (int) CarpetServer.settingsManager.getCarpetRule("simulationDistance").value();
        ctx.getSource().sendSuccess(() -> Component.literal(String.format(Translations.tr("panyaaa.commands.simulation.get"), distance)), false);

        return Command.SINGLE_SUCCESS;
    }
}
