package com.panyaaa256.commands;

import carpet.utils.CommandHelper;
import carpet.utils.Translations;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.panyaaa256.PanyaaaSetting;
import com.panyaaa256.utils.ChunkPositions;
import com.panyaaa256.utils.ChunkRange;
import com.panyaaa256.utils.ChunkTickets;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;
import java.util.NavigableMap;
import java.util.stream.Collectors;

public class CustomloadCommand {

    private static final int DEFAULT_LEVEL = ChunkMap.FORCED_TICKET_LEVEL;

    private static final SuggestionProvider<CommandSourceStack> CHUNK_XZ = (ctx, builder) -> {
        ChunkPos pos = targetChunk(ctx.getSource());
        return SharedSuggestionProvider.suggest(
                List.of(String.valueOf(ChunkPositions.x(pos)), ChunkPositions.x(pos) + " " + ChunkPositions.z(pos)), builder
        );
    };
    private static final SuggestionProvider<CommandSourceStack> CHUNK_Z = (ctx, builder) -> SharedSuggestionProvider.suggest(
            List.of(String.valueOf(ChunkPositions.z(targetChunk(ctx.getSource())))), builder
    );
    private static final Command<CommandSourceStack> ADD = CustomloadCommand::add;
    private static final Command<CommandSourceStack> REMOVE = CustomloadCommand::remove;
    private static final Command<CommandSourceStack> LIST = CustomloadCommand::list;
    private static final Command<CommandSourceStack> CHECK = CustomloadCommand::check;

    private static ChunkPos targetChunk(CommandSourceStack source) {
        if (source.getEntity() instanceof Player player) {
            HitResult hit = player.pick(20.0D, 0.0F, false);
            if (hit.getType() == HitResult.Type.BLOCK) {
                return ChunkPositions.containing(((BlockHitResult) hit).getBlockPos());
            }
        }
        return ChunkPositions.containing(BlockPos.containing(source.getPosition()));
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher
                .register(Commands.literal("customload")
                        .requires(stack -> CommandHelper.canUseCommand(stack, PanyaaaSetting.commandCustomload))
                        .then(Commands.literal("add")
                                .then(chunkX("cx1")
                                        .then(chunkZ("cz1")
                                                .executes(ADD)
                                                .then(level())
                                                .then(Commands.literal("to")
                                                        .then(chunkX("cx2")
                                                                .then(chunkZ("cz2")
                                                                        .executes(ADD)
                                                                        .then(level())))))))
                        .then(Commands.literal("remove")
                                .then(chunkX("cx1")
                                        .then(chunkZ("cz1")
                                                .executes(REMOVE)
                                                .then(Commands.literal("to")
                                                        .then(chunkX("cx2")
                                                                .then(chunkZ("cz2")
                                                                        .executes(REMOVE)))))))
                        .then(Commands.literal("query")
                                .executes(LIST)
                                .then(chunkX("cx1")
                                        .then(chunkZ("cz1")
                                                .executes(CHECK)))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> chunkX(String name) {
        return Commands.argument(name, IntegerArgumentType.integer()).suggests(CHUNK_XZ);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> chunkZ(String name) {
        return Commands.argument(name, IntegerArgumentType.integer()).suggests(CHUNK_Z);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> level() {
        return Commands.argument("level", IntegerArgumentType.integer(ChunkTickets.MIN_LEVEL, ChunkTickets.MAX_LEVEL)).executes(CustomloadCommand.ADD);
    }

    private static ChunkRange range(CommandContext<CommandSourceStack> ctx) {
        ChunkPos from = new ChunkPos(IntegerArgumentType.getInteger(ctx, "cx1"), IntegerArgumentType.getInteger(ctx, "cz1"));
        ChunkPos to = has(ctx, "cx2")
                ? new ChunkPos(IntegerArgumentType.getInteger(ctx, "cx2"), IntegerArgumentType.getInteger(ctx, "cz2"))
                : from;
        return ChunkRange.of(from, to);
    }

    private static int ticketLevel(CommandContext<CommandSourceStack> ctx) {
        return has(ctx, "level") ? IntegerArgumentType.getInteger(ctx, "level") : DEFAULT_LEVEL;
    }

    private static boolean has(CommandContext<CommandSourceStack> ctx, String name) {
        return ctx.getNodes().stream().anyMatch(node -> node.getNode().getName().equals(name));
    }

    private static int add(CommandContext<CommandSourceStack> ctx) {

        CommandSourceStack source = ctx.getSource();
        String dimension = dimension(source);
        ChunkRange range = range(ctx);
        int level = ticketLevel(ctx);

        final int MAX_COUNT = PanyaaaSetting.customloadLimit;

        if (range.count() > MAX_COUNT) {
            source.sendFailure(Component.literal(String.format((Translations.tr("panyaaa.commands.customload.toobig")), MAX_COUNT, range.count())));
            return 0;
        }

        List<ChunkPos> loaded = ChunkTickets.add(source.getLevel(), range, level);

        if (loaded.isEmpty()) {
            source.sendFailure(Component.literal(Translations.tr("panyaaa.commands.customload.add.none")));
            return 0;
        }

        if (loaded.size() == 1) {
            ChunkPos chunk = loaded.getFirst();
            source.sendSuccess(() -> Component.literal(String.format(
                    Translations.tr("panyaaa.commands.customload.add.single"), chunk, dimension, level)), true);
        } else {
            source.sendSuccess(() -> Component.literal(String.format(
                    Translations.tr("panyaaa.commands.customload.add.multiple"), loaded.size(), dimension, range.min(), range.max(), level)), true);
        }

        return loaded.size();
    }

    private static int remove(CommandContext<CommandSourceStack> ctx) {

        CommandSourceStack source = ctx.getSource();
        String dimension = dimension(source);
        ChunkRange range = range(ctx);

        List<ChunkPos> released = ChunkTickets.remove(source.getLevel(), range);

        if (released.isEmpty()) {
            source.sendFailure(Component.literal(Translations.tr("panyaaa.commands.customload.remove.none")));
            return 0;
        }

        if (released.size() == 1) {
            ChunkPos chunk = released.getFirst();
            source.sendSuccess(() -> Component.literal(String.format(
                    Translations.tr("panyaaa.commands.customload.remove.single"), chunk, dimension)), true);
        } else {
            source.sendSuccess(() -> Component.literal(String.format(
                    Translations.tr("panyaaa.commands.customload.remove.multiple"), released.size(), dimension, range.min(), range.max())), true);
        }

        return released.size();
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {

        CommandSourceStack source = ctx.getSource();
        ServerLevel serverLevel = source.getLevel();
        String dimension = dimension(source);

        NavigableMap<Integer, List<ChunkPos>> byLevel = ChunkTickets.byLevel(serverLevel);

        if (byLevel.isEmpty()) {
            source.sendFailure(Component.literal(String.format(Translations.tr("panyaaa.commands.customload.list.none"), dimension)));
            return 0;
        }

        int count = ChunkTickets.count(serverLevel);
        if (count == 1) {
            source.sendSuccess(() -> Component.literal(String.format(
                    Translations.tr("panyaaa.commands.customload.list.single"), dimension)), false);
        } else {
            source.sendSuccess(() -> Component.literal(String.format(
                    Translations.tr("panyaaa.commands.customload.list.multiple"), count, dimension)), false);
        }

        byLevel.forEach((level, chunks) -> {
            if (chunks.size() == 1) {
                source.sendSuccess(() -> Component.literal(String.format(
                        Translations.tr("panyaaa.commands.customload.list.level.single"), level, join(chunks))), false);
            } else {
                source.sendSuccess(() -> Component.literal(String.format(
                        Translations.tr("panyaaa.commands.customload.list.level.multiple"), level, chunks.size(), join(chunks))), false);
            }
        });

        return count;
    }

    private static int check(CommandContext<CommandSourceStack> ctx) {

        CommandSourceStack source = ctx.getSource();
        ServerLevel serverLevel = source.getLevel();
        String dimension = dimension(source);
        ChunkPos chunk = new ChunkPos(IntegerArgumentType.getInteger(ctx, "cx1"), IntegerArgumentType.getInteger(ctx, "cz1"));

        List<Integer> levels = ChunkTickets.levelsAt(serverLevel, chunk);

        if (levels.isEmpty()) {
            source.sendFailure(Component.literal(String.format(Translations.tr("panyaaa.commands.customload.query.none"), ChunkPositions.x(chunk), ChunkPositions.z(chunk), dimension)));
            return 0;
        }

        String key = levels.size() == 1
                ? "panyaaa.commands.customload.query.single"
                : "panyaaa.commands.customload.query.multiple";
        source.sendSuccess(() -> Component.literal(
                String.format(Translations.tr(key), ChunkPositions.x(chunk), ChunkPositions.z(chunk), dimension, join(levels))), false);

        return Command.SINGLE_SUCCESS;
    }

    private static String dimension(CommandSourceStack source) {
        return source.getLevel().dimension().identifier().toString();
    }

    private static String join(List<?> values) {
        return values.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }
}
