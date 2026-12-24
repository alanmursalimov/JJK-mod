package com.jjkfruits.client;

import com.jjkfruits.client.fx.FxConfig;
import com.jjkfruits.network.ScreenFxPayload;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Client-side full-screen flashes and camera shake. */
public final class ScreenFx {
    private static int flashColor;
    private static float flashAlpha;
    private static int flashTicks;
    private static int flashTotal;
    private static float shakeStrength;
    private static int shakeTicks;
    private static int shakeTotal;
    private static final RandomSource RANDOM = RandomSource.create();

    private ScreenFx() {
    }

    public static void receive(ScreenFxPayload p) {
        if (p.kind() == ScreenFxPayload.FLASH) {
            flash(p.color(), p.strength(), p.ticks());
        } else if (p.kind() == ScreenFxPayload.SHAKE) {
            shake(p.strength(), p.ticks());
        }
    }

    public static void flash(int color, float alpha, int ticks) {
        flashColor = color & 0xFFFFFF;
        flashAlpha = FxConfig.flashAlpha(Math.min(1.0F, alpha));
        flashTicks = flashTotal = Math.max(1, ticks);
    }

    public static void shake(float strength, int ticks) {
        if (!FxConfig.reducedFlashes() && strength >= shakeStrength * (shakeTicks / (float) Math.max(1, shakeTotal))) {
            shakeStrength = strength;
            shakeTicks = shakeTotal = Math.max(1, ticks);
        }
    }

    static void tick() {
        if (flashTicks > 0) {
            flashTicks--;
        }
        if (shakeTicks > 0) {
            shakeTicks--;
        }
    }

    static void renderFlash(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (flashTicks <= 0) {
            return;
        }
        float a = flashAlpha * (flashTicks / (float) flashTotal);
        int alpha = (int) (a * 255) & 0xFF;
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), alpha << 24 | flashColor);
    }

    static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (shakeTicks <= 0) {
            return;
        }
        float s = shakeStrength * (shakeTicks / (float) shakeTotal) * 2.5F;
        event.setYaw(event.getYaw() + (RANDOM.nextFloat() - 0.5F) * s);
        event.setPitch(event.getPitch() + (RANDOM.nextFloat() - 0.5F) * s);
        event.setRoll(event.getRoll() + (RANDOM.nextFloat() - 0.5F) * s * 0.6F);
    }
}
