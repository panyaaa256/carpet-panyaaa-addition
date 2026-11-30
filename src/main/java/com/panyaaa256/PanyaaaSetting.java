package com.panyaaa256;

import carpet.api.settings.CarpetRule;
import carpet.api.settings.Rule;
import carpet.api.settings.RuleCategory;
import carpet.api.settings.Validator;
import com.panyaaa256.optimization.ParityOptimizations;
import net.minecraft.commands.CommandSourceStack;

import java.util.Set;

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

    private static class ParityOptimizationsValidator extends Validator<ParityOptimizations.Mode> {
        @Override
        public ParityOptimizations.Mode validate(CommandSourceStack source, CarpetRule<ParityOptimizations.Mode> currentRule,
                                                 ParityOptimizations.Mode newValue, String string) {
            ParityOptimizations.setMode(newValue);
            return newValue;
        }
    }

    @Rule(
            categories = {PANYAAA, RuleCategory.OPTIMIZATION},
            validators = ParityOptimizationsValidator.class
    )
    public static ParityOptimizations.Mode parityOptimizations = ParityOptimizations.Mode.FALSE;

    private static class ParityOptimizationsExcludeValidator extends Validator<String> {
        @Override
        public String validate(CommandSourceStack source, CarpetRule<String> currentRule, String newValue, String string) {
            Set<ParityOptimizations.Feature> excluded = ParityOptimizations.parseExcluded(newValue);
            if (excluded == null) {
                return null;
            }
            ParityOptimizations.setExcluded(excluded);
            return ParityOptimizations.formatExcluded(excluded);
        }

        @Override
        public String description() {
            return "none, or any of explosion, ticking-range, piston-entity-push, piston-border separated by commas";
        }
    }

    @Rule(
            options = {"none", "explosion", "ticking-range", "piston-entity-push", "piston-border"},
            categories = {PANYAAA, RuleCategory.OPTIMIZATION},
            strict = false,
            validators = ParityOptimizationsExcludeValidator.class
    )
    public static String parityOptimizationsExclude = ParityOptimizations.NONE;
}
