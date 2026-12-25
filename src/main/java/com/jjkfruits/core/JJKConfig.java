package com.jjkfruits.core;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config (per world, synced to clients): who may hold which powers. */
public final class JJKConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue EXCLUSIVE_POWERS = B
        .comment("Each power has only one holder in the world at a time.")
        .define("exclusivePowers", true);
    public static final ModConfigSpec.IntValue MAX_POWERS = B
        .comment("How many powers one player can earn through quests. Operator commands ignore this.")
        .defineInRange("maxPowers", 3, 1, 14);
    public static final ModConfigSpec.BooleanValue TEST_COMMANDS = B
        .comment("Operators may use /jjk give, remove, energy and cooldowns. Turn it off for a real game")
        .define("testCommands", true);

    private static final ModConfigSpec SPEC = B.build();

    private JJKConfig() {
    }

    public static boolean testCommands() {
        return SPEC.isLoaded() && TEST_COMMANDS.get();
    }

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC);
    }
}
