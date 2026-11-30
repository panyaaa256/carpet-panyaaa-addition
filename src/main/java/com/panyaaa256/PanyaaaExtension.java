package com.panyaaa256;

import carpet.CarpetExtension;
import carpet.CarpetServer;
import carpet.utils.Translations;
import com.mojang.brigadier.CommandDispatcher;
import com.panyaaa256.commands.CustomloadCommand;
import com.panyaaa256.commands.HandRestockCommand;
import com.panyaaa256.commands.PanyaaaCommand;
import com.panyaaa256.commands.SimulationCommand;
import com.panyaaa256.commands.ViewCommand;
import com.panyaaa256.optimization.selfcheck.SelfCheck;
import com.panyaaa256.utils.HandRestock;
import net.fabricmc.api.ModInitializer;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

public class PanyaaaExtension implements ModInitializer, CarpetExtension {
    public static final String MOD_ID = "carpet-panyaaa-addition";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext commandBuildContext) {
        ViewCommand.register(dispatcher);
        SimulationCommand.register(dispatcher);
        CustomloadCommand.register(dispatcher);
        HandRestockCommand.register(dispatcher);
        PanyaaaCommand.register(dispatcher);
    }

    @Override
    public void onTick(MinecraftServer server) {
        HandRestock.onTick(server);
    }

    @Override
    public void onGameStarted() {
        CarpetServer.settingsManager.parseSettingsClass(PanyaaaSetting.class);
    }

    @Override
    public Map<String, String> canHasTranslations(String lang) {
        Map<String, String> map = new HashMap<>(Translations.getTranslationFromResourcePath("assets/panyaaa/lang/en_us.json"));
        if (!"en_us".equals(lang)) {
            map.putAll(Translations.getTranslationFromResourcePath("assets/panyaaa/lang/" + lang + ".json"));
        }
        return map;
    }

    @Override
    public void onInitialize() {
        LOGGER.info("Hello Fabric world!");
        if (SelfCheck.enabled()) {
            LOGGER.warn("[selfcheck] -D{}=true: enabled parityOptimizations also run the original code, and the game uses its result; see /panyaaa selfcheck", SelfCheck.PROPERTY);
        }
        CarpetServer.manageExtension(this);
    }
}
