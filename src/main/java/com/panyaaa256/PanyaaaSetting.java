package com.panyaaa256;

import carpet.api.settings.CarpetRule;
import carpet.api.settings.Rule;
import carpet.api.settings.RuleCategory;
import carpet.api.settings.Validator;
import com.panyaaa256.optimization.explosion.ExplosionGridMode;
import com.panyaaa256.optimization.explosion.LithiumExplosionCompat;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

public class PanyaaaSetting {

    public static final String PANYAAA = "panyaaa";

    @Rule(categories = {PANYAAA, RuleCategory.COMMAND, RuleCategory.SURVIVAL})
    public static String commandView = "false";

    @Rule(categories = {PANYAAA, RuleCategory.COMMAND, RuleCategory.SURVIVAL})
    public static String commandSimulation = "false";

    @Rule(categories = {PANYAAA, RuleCategory.COMMAND, RuleCategory.SURVIVAL})
    public static String commandCustomload = "false";

    private static class CustomloadLimitValidator extends Validator<Integer> {
        @Override
        public Integer validate(CommandSourceStack source, CarpetRule<Integer> currentRule, Integer newValue, String string) {
            return (newValue > 0 && newValue <= 20000000) ? newValue : null;
        }

        @Override
        public String description() {
            return "You must choose a value from 1 to 20M";
        }
    }

    @Rule(
            options = {"256"},
            categories = RuleCategory.SURVIVAL,
            strict = false,
            validators = CustomloadLimitValidator.class
    )
    public static int customloadLimit = 256;

    @Rule(categories = {PANYAAA, RuleCategory.SURVIVAL})
    public static boolean suggestDefaultFakePlayerNames = true;

    @Rule(categories = {PANYAAA, RuleCategory.COMMAND, RuleCategory.SURVIVAL})
    public static boolean allowNonOpFakePlayerGameModes = false;

    @Rule(categories = {PANYAAA, RuleCategory.SURVIVAL})
    public static boolean legacyRandomTickRange = false;

    @Rule(categories = {PANYAAA, RuleCategory.COMMAND, RuleCategory.SURVIVAL})
    public static boolean serverSideHandRestock = false;

    private static class HandRestockThresholdValidator extends Validator<Integer> {
        @Override
        public Integer validate(CommandSourceStack source, CarpetRule<Integer> currentRule, Integer newValue, String string) {
            return (newValue >= -1 && newValue <= 64) ? newValue : null;
        }

        @Override
        public String description() {
            return "-1 for automatic (derived from ping), 0 to disable, or 1 to 64 for a fixed threshold";
        }
    }

    @Rule(
            options = {"-1", "4", "8", "16", "32"},
            categories = {PANYAAA, RuleCategory.SURVIVAL},
            strict = false,
            validators = HandRestockThresholdValidator.class
    )
    public static int serverSideHandRestockThreshold = -1;

    @Rule(categories = {PANYAAA, RuleCategory.OPTIMIZATION})
    public static boolean optimizedRulesSelfCheck = false;

    private static class ExplosionGridValidator extends Validator<ExplosionGridMode> {
        @Override
        public ExplosionGridMode validate(CommandSourceStack source, CarpetRule<ExplosionGridMode> currentRule, ExplosionGridMode newValue, String string) {
            if (newValue == ExplosionGridMode.LITHIUM && !LithiumExplosionCompat.available()) {
                String message = "Lithium's world.explosions.block_raycast is not active, so optimizedExplosionGrid lithium runs as vanilla";
                PanyaaaExtension.LOGGER.warn(message);
                if (source != null) {
                    source.sendSuccess(() -> Component.literal(message), false);
                }
            }
            return newValue;
        }
    }

    @Rule(
            categories = {PANYAAA, RuleCategory.OPTIMIZATION},
            validators = ExplosionGridValidator.class
    )
    public static ExplosionGridMode optimizedExplosionGrid = ExplosionGridMode.FALSE;

    @Rule(categories = {PANYAAA, RuleCategory.OPTIMIZATION})
    public static boolean optimizedTickingRangeCheck = false;

    @Rule(categories = {PANYAAA, RuleCategory.OPTIMIZATION})
    public static boolean optimizedPistonEntityPush = false;

    @Rule(categories = {PANYAAA, RuleCategory.OPTIMIZATION})
    public static boolean optimizedPistonBorderCheck = false;
}
