package com.jjkfruits.chars.mori.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.mori.InkFxPayload;
import com.jjkfruits.chars.mori.OpenArchivePayload;
import com.jjkfruits.chars.mori.Scroll;
import com.jjkfruits.chars.mori.Scrolls;
import com.jjkfruits.client.JJKClient;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client-only setup of the Ink Archivist (called from JJKClient, client dist only). */
public final class MoriClient {
    private static final float HUD_SCALE = 0.55F;

    private MoriClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, e -> {
            e.register(InkFxPayload.TYPE, (p, ctx) -> InkFx.receive(p));
            e.register(OpenArchivePayload.TYPE, (p, ctx) -> Minecraft.getInstance().setScreen(new ArchiveScreen()));
        });
        modBus.addListener(RegisterRenderStateModifiersEvent.class, InkMarks::registerModifiers);
        modBus.addListener(EntityRenderersEvent.AddLayers.class, InkMarks::addLayers);
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAbove(VanillaGuiLayers.HOTBAR, JJKFruits.id("mori_scroll"), MoriClient::hud));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> InkFx.tick());
        NeoForge.EVENT_BUS.addListener(ExtractLevelRenderStateEvent.class, InkFx::extract);
        NeoForge.EVENT_BUS.addListener(SubmitCustomGeometryEvent.class, InkFx::submit);
        NeoForge.EVENT_BUS.addListener(RenderLivingEvent.Pre.class, e -> InkMarks.beforeBody(e));
    }

    /** While an ink technique is selected: the scroll that is released next, above the energy bar. */
    private static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || player.isSpectator()) {
            return;
        }
        Technique t = JJKClient.selectedTechnique(CursedData.get(player));
        Scrolls scrolls = Scrolls.get(player);
        Scroll s = scrolls.nextToRelease();
        if (t == null || t.owner != Sorcerer.MORI || scrolls.list.isEmpty()) {
            return;
        }
        Font font = mc.font;
        int right = g.guiWidth() - 8;
        int bottom = g.guiHeight() - 58;
        int textRight = right;
        if (s != null) {
            int height = Mth.ceil(ArchiveScreen.STRIP_H * HUD_SCALE);
            textRight = right - Mth.ceil(ArchiveScreen.STRIP_W * HUD_SCALE) - 4;
            g.pose().pushMatrix();
            g.pose().translate(right - ArchiveScreen.STRIP_W * HUD_SCALE, bottom - height);
            g.pose().scale(HUD_SCALE, HUD_SCALE);
            ArchiveScreen.strip(g, font, s, 1.0F);
            g.pose().popMatrix();
            g.text(font, s.name(), textRight - font.width(s.name()), bottom - 20, 0xFFF3E2B4, true);
        }
        Component out = Component.translatable("hud.jjkfruits.mori.out", scrolls.out(), Scrolls.MAX_OUT);
        g.text(font, out, textRight - font.width(out), bottom - 10, 0xFFB9C0E8, true);
    }
}
