package com.jjkfruits.sukuna.client;

import com.jjkfruits.sukuna.network.SukunaChantPayload;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Big chant text in the middle of the screen ("Scale of the Dragon. Recoil. Twin Meteors."). */
public final class ChantOverlay {
    private static Component text = Component.empty();
    private static int color;
    private static int ticks;
    private static int total;

    private ChantOverlay() {
    }

    static void receive(SukunaChantPayload p) {
        text = Component.translatable(p.key());
        color = p.color() & 0xFFFFFF;
        ticks = total = Math.max(1, p.ticks());
    }

    static void tick() {
        if (ticks > 0) {
            ticks--;
        }
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (ticks <= 0 || Minecraft.getInstance().options.hideGui) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        float life = ticks / (float) total;
        float alpha = Math.min(1.0F, life * 3.0F);
        int a = Math.max(8, (int) (alpha * 255)) << 24;
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2.0F, g.guiHeight() / 3.0F);
        g.pose().scale(2.0F, 2.0F);
        g.centeredText(font, text, 0, 0, a | color);
        g.pose().popMatrix();
    }
}
