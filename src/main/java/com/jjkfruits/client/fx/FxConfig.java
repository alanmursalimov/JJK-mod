package com.jjkfruits.client.fx;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Client config: how much of the effects this player wants to see. */
public final class FxConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    private static final ModConfigSpec.BooleanValue SIMPLE_VISUALS = B
        .comment("Draw domains with plain blocks and particles instead of shaders. Turn this on for weak graphics cards or if a domain looks broken.")
        .translation("jjkfruits.configuration.simpleVisuals")
        .define("simpleVisuals", false);
    private static final ModConfigSpec.BooleanValue REDUCED_FLASHES = B
        .comment("Dim full-screen flashes and calm down flickering lights.")
        .translation("jjkfruits.configuration.reducedFlashes")
        .define("reducedFlashes", false);

    private static final ModConfigSpec SPEC = B.build();
    private static final float DIMMED_FLASH = 0.2F;

    private FxConfig() {
    }

    /** Registers the file and the config screen in the mod list. */
    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    public static boolean simpleVisuals() {
        return SPEC.isLoaded() && SIMPLE_VISUALS.get();
    }

    public static boolean reducedFlashes() {
        return SPEC.isLoaded() && REDUCED_FLASHES.get();
    }

    /** The opacity a full-screen flash may have. */
    public static float flashAlpha(float alpha) {
        return reducedFlashes() ? Math.min(alpha, DIMMED_FLASH) : alpha;
    }
}
