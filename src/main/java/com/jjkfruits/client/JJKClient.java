package com.jjkfruits.client;

import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.chars.todo.client.TodoClient;
import com.jjkfruits.chars.nanami.client.NanamiClient;
import com.jjkfruits.chars.megumi.client.MegumiClient;
import com.jjkfruits.chars.yuta.client.YutaClient;
import com.jjkfruits.chars.hakari.client.HakariClient;
import com.jjkfruits.chars.higuruma.client.HigurumaClient;
import com.jjkfruits.chars.jogo.client.JogoClient;
import com.jjkfruits.chars.kashimo.client.KashimoClient;
import com.jjkfruits.chars.choso.client.ChosoClient;
import com.jjkfruits.chars.inumaki.client.InumakiClient;
import com.jjkfruits.chars.toji.client.TojiClient;
import com.jjkfruits.chars.mahito.client.MahitoClient;
import com.jjkfruits.summons.client.SummonsClient;
import com.jjkfruits.gojo.client.GojoClient;
import com.jjkfruits.network.ScreenFxPayload;
import com.jjkfruits.network.UseTechniquePayload;
import com.jjkfruits.sukuna.client.SukunaClient;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client entry point: keys, HUD and screen effects. Character client code hooks in through GojoClient/SukunaClient. */
@Mod(value = JJKFruits.MOD_ID, dist = Dist.CLIENT)
public final class JJKClient {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(JJKFruits.id("techniques"));

    public static final KeyMapping USE = new KeyMapping("key.jjkfruits.use", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping CYCLE = new KeyMapping("key.jjkfruits.cycle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);
    public static final KeyMapping CYCLE_BACK = new KeyMapping("key.jjkfruits.cycle_back", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY);
    public static final KeyMapping DOMAIN = new KeyMapping("key.jjkfruits.domain", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);
    public static final KeyMapping INFINITY = new KeyMapping("key.jjkfruits.infinity", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);
    /** Opens Toji's Weapon Worm directly. */
    public static final KeyMapping WEAPON_WORM = new KeyMapping("key.jjkfruits.weapon_worm", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, CATEGORY);

    /** Ticks the use key must be held before the character ring opens (about 0.3 s). */
    private static final int LONG_PRESS_TICKS = 7;
    /** Ticks the use key has been held since a press (-1 = no press being tracked). */
    private static int useHold = -1;
    /** After the ring (or a long press): ignore the use key until it is physically released. */
    private static boolean useNeedsRelease;

    public JJKClient(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        com.jjkfruits.client.fx.DomainVisuals.init(modBus, container);
        com.jjkfruits.client.fx.HandSigns.init(modBus);
        com.jjkfruits.client.fx.ColorDrain.init(modBus);
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> {
            e.registerCategory(CATEGORY);
            e.register(USE);
            e.register(CYCLE);
            e.register(CYCLE_BACK);
            e.register(DOMAIN);
            e.register(INFINITY);
            e.register(WEAPON_WORM);
        });
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAbove(VanillaGuiLayers.HOTBAR, JJKFruits.id("cursed_hud"), CursedHud::render));
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, e -> e.register(ScreenFxPayload.TYPE, (p, ctx) -> ScreenFx.receive(p)));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> onClientTick());
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeCameraAngles.class, ScreenFx::onCamera);

        FovLock.register();
        GojoClient.init(modBus);
        SukunaClient.init(modBus);
        TodoClient.init(modBus);
        NanamiClient.init(modBus);
        MegumiClient.init(modBus);
        YutaClient.init(modBus);
        HakariClient.init(modBus);
        HigurumaClient.init(modBus);
        JogoClient.init(modBus);
        KashimoClient.init(modBus);
        ChosoClient.init(modBus);
        InumakiClient.init(modBus);
        TojiClient.init(modBus);
        MahitoClient.init(modBus);
        SummonsClient.init(modBus);
        com.jjkfruits.curse.client.CurseClient.init(modBus);
        com.jjkfruits.boss.client.BossClient.init(modBus);
        com.jjkfruits.chars.mori.client.MoriClient.init(modBus);
        com.jjkfruits.story.client.PeopleClient.init(modBus);
        com.jjkfruits.client.story.StoryClient.init(modBus);
        com.jjkfruits.guardian.client.GuardianClient.init(modBus);
    }

    /** The technique the use key fires: the selected character's selected technique. */
    public static Technique selectedTechnique(CursedData data) {
        return CharacterSelection.selectedTechnique(data);
    }

    /** Whether the use key is physically held (not affected by screens resetting key states). */
    static boolean useHeld(Minecraft mc) {
        InputConstants.Key key = USE.getKey();
        long window = mc.getWindow().handle();
        if (key.getType() == InputConstants.Type.KEYSYM) {
            return GLFW.glfwGetKey(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return USE.isDown();
    }

    /**
     * Which domain the domain key casts: the domain of the selected character (ring) if it has one and it is usable;
     * otherwise the domain the player has open (so V dismisses it); otherwise a borrowed domain first (Hakari's jackpot:
     * Unlimited Void), then the domain of the fruit whose technique is selected, then the first usable domain of an
     * owned fruit. The server decides what the press does: the open domain of that character is dismissed, another
     * one is cast (over an own open domain of another character: a clash by rank).
     */
    private static Technique domainToCast(CursedData data) {
        Sorcerer chosen = CharacterSelection.current(data);
        if (chosen != null) {
            Technique d = Techniques.domainOf(chosen);
            if (d != null && Techniques.canUse(data, d)) {
                return d;
            }
        }
        Sorcerer open = com.jjkfruits.domain.DomainManager.openDomainOwner(data);
        if (open != null) {
            Technique d = Techniques.domainOf(open);
            if (d != null && Techniques.canUse(data, d)) {
                return d;
            }
        }
        for (Sorcerer s : data.borrowed()) {
            Technique d = Techniques.domainOf(s);
            if (d != null && Techniques.canUse(data, d)) {
                return d;
            }
        }
        Technique sel = selectedTechnique(data);
        if (sel != null && sel.owner != Sorcerer.SHARED) {
            Technique d = Techniques.domainOf(sel.owner);
            if (d != null && Techniques.canUse(data, d)) {
                return d;
            }
        }
        for (Sorcerer s : data.owned()) {
            Technique d = Techniques.domainOf(s);
            if (d != null && Techniques.canUse(data, d)) {
                return d;
            }
        }
        return null;
    }

    private static void onClientTick() {
        ScreenFx.tick();
        InfusionAura.tick();
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        CursedData data = CursedData.get(player);
        while (CYCLE.consumeClick()) {
            CharacterSelection.cycle(player, data, 1);
        }
        while (CYCLE_BACK.consumeClick()) {
            CharacterSelection.cycle(player, data, -1);
        }
        tickUseKey(mc, player, data);
        while (DOMAIN.consumeClick()) {
            Technique domain = domainToCast(data);
            if (domain != null) {
                ClientPacketDistributor.sendToServer(new UseTechniquePayload(domain.id));
            }
        }
        while (INFINITY.consumeClick()) {
            Technique inf = Techniques.get("infinity");
            if (inf != null && Techniques.canUse(data, inf)) {
                ClientPacketDistributor.sendToServer(new UseTechniquePayload("infinity"));
            }
        }
        while (WEAPON_WORM.consumeClick()) {
            Technique worm = Techniques.get("weapon_worm");
            if (worm != null && Techniques.canUse(data, worm)) {
                ClientPacketDistributor.sendToServer(new UseTechniquePayload("weapon_worm"));
            }
        }
    }

    /**
     * Use key: a short press fires the selected technique when the key is released (so a long press can open the
     * character ring instead without ever firing); a hold of {@link #LONG_PRESS_TICKS} opens the ring.
     */
    private static void tickUseKey(Minecraft mc, LocalPlayer player, CursedData data) {
        if (mc.screen != null) {
            // some other screen opened (it already reset the key): drop any press in progress without firing
            useHold = -1;
            while (USE.consumeClick()) {
            }
            return;
        }
        if (useNeedsRelease) {
            while (USE.consumeClick()) {
            }
            if (!useHeld(mc)) {
                useNeedsRelease = false;
            }
            return;
        }
        while (USE.consumeClick()) {
            if (useHold < 0) {
                useHold = 0;
            }
        }
        if (useHold < 0) {
            return;
        }
        if (useHeld(mc)) {
            useHold++;
            if (useHold >= LONG_PRESS_TICKS) {
                useHold = -1;
                useNeedsRelease = true;
                if (!CharacterSelection.members(data).isEmpty() && player.isAlive()) {
                    mc.setScreen(new CharacterRingScreen());
                }
            }
        } else {
            useHold = -1;
            Technique t = selectedTechnique(data);
            if (t != null) {
                ClientPacketDistributor.sendToServer(new UseTechniquePayload(t.id));
            }
        }
    }
}
