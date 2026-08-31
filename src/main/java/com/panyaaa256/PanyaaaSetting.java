package com.panyaaa256;

import carpet.api.settings.Rule;
import carpet.api.settings.RuleCategory;

public class PanyaaaSetting {

    public static final String PANYAAA = "panyaaa";

    @Rule(categories = {PANYAAA, RuleCategory.COMMAND, RuleCategory.SURVIVAL})
    public static String commandView = "false";

    @Rule(categories = {PANYAAA, RuleCategory.COMMAND, RuleCategory.SURVIVAL})
    public static String commandSimulation = "false";

    @Rule(categories = {PANYAAA, RuleCategory.SURVIVAL})
    public static boolean suggestDefaultFakePlayerNames = true;

    @Rule(categories = {PANYAAA, RuleCategory.COMMAND, RuleCategory.SURVIVAL})
    public static boolean allowNonOpFakePlayerGameModes = false;
}
