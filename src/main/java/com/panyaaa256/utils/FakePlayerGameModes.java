package com.panyaaa256.utils;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.serialization.MapCodec;
import com.panyaaa256.PanyaaaSetting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.NonNull;

import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public final class FakePlayerGameModes {

    public static final Set<GameType> NON_OP_MODES = Set.of(GameType.SURVIVAL, GameType.SPECTATOR);

    private FakePlayerGameModes() {
    }

    public static boolean isAllowed(CommandSourceStack source, GameType mode) {
        if (Commands.LEVEL_GAMEMASTERS.check(source.permissions())) {
            return true;
        }
        return PanyaaaSetting.allowNonOpFakePlayerGameModes && NON_OP_MODES.contains(mode);
    }

    public static CompletableFuture<Suggestions> suggest(CommandSourceStack source, SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(
                Arrays.stream(GameType.values()).filter(mode -> isAllowed(source, mode)).map(GameType::getName),
                builder);
    }

    public static PermissionCheck gate(PermissionCheck original) {
        return new Gate(original);
    }

    private record Gate(PermissionCheck original) implements PermissionCheck {
        @Override
        public boolean check(@NonNull PermissionSet permissions) {
            return PanyaaaSetting.allowNonOpFakePlayerGameModes || original.check(permissions);
        }

        @Override
        public @NonNull MapCodec<? extends PermissionCheck> codec() {
            return original.codec();
        }
    }
}
