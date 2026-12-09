package com.jjkfruits.chars.yuta.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.yuta.YutaContent;
import com.jjkfruits.chars.yuta.YutaTechniques;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Client-side setup for Yuta (renderers, client payload handlers, Rika's timer). Called from JJKClient. */
public final class YutaClient {
    private YutaClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class,
            e -> e.registerEntityRenderer(YutaContent.DOMAIN_SWORD.get(), DomainSwordRenderer::new));
        modBus.addListener(RegisterGuiLayersEvent.class,
            e -> e.registerAbove(VanillaGuiLayers.HOTBAR, JJKFruits.id("yuta_rika_timer"), YutaClient::renderRikaTimer));
    }

    /**
     * While Rika is out: "Rika 4:32" above the cursed energy bar (bottom right), pink; in the last 30 seconds red
     * and blinking.
     */
    private static void renderRikaTimer(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.has(Sorcerer.YUTA) || !YutaTechniques.isRikaOn(data)) {
            return;
        }
        double until = data.getVar(YutaTechniques.RIKA_UNTIL, -1.0);
        if (until < 0) {
            return;
        }
        long now = player.level().getGameTime();
        long left = Math.max(0L, (long) until - now);
        long secs = (left + 19) / 20;
        String time = secs / 60 + ":" + (secs % 60 < 10 ? "0" : "") + secs % 60;
        Component text = Component.translatable("hud.jjkfruits.yuta.rika_timer", time);
        int color = 0xFFFFB0E0;
        if (secs <= 30) {
            color = (player.tickCount / 5) % 2 == 0 ? 0xFFFF4040 : 0xFFFFB0B0;
        }
        Font font = mc.font;
        int right = g.guiWidth() - 8;
        // same anchor as CursedHud: energy text at y - 10, burnout at y - 20
        int y = g.guiHeight() - 34;
        boolean burnout = data.cooldownEnd(CursedPowers.BURNOUT) > now;
        int ty = y - (burnout ? 30 : 20);
        g.text(font, text, right - font.width(text), ty, color, true);
    }
}
