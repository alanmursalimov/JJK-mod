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

    /** Index into {@link Techniques#cycleFor} of the selected technique (client only). */
    private static int selected;
    /** For a player with both fruits: which domain the domain key opens. Follows the selected technique. */

    public JJKClient(IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> {
            e.registerCategory(CATEGORY);
            e.register(USE);
            e.register(CYCLE);
            e.register(CYCLE_BACK);
            e.register(DOMAIN);
            e.register(INFINITY);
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
    }

    private static void cycle(net.minecraft.client.player.LocalPlayer player, CursedData data, int step) {
        List<Technique> list = Techniques.cycleFor(data);
        if (!list.isEmpty()) {
            selected = Math.floorMod(selected + step, list.size());
            Technique t = list.get(selected);
            player.sendOverlayMessage(Component.empty().append(t.name()).withColor(t.owner.color));
        }
    }

    public static Technique selectedTechnique(CursedData data) {
        List<Technique> list = Techniques.cycleFor(data);
        if (list.isEmpty()) {
            return null;
        }
        selected = Math.floorMod(selected, list.size());
        return list.get(selected);
    }

    /**
     * Which domain the domain key casts: a borrowed domain first (Hakari's jackpot: Unlimited Void), then the domain
     * of the fruit whose technique is selected, otherwise the first usable domain of an owned fruit.
     */
    private static Technique domainToCast(CursedData data) {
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
            cycle(player, data, 1);
        }
        while (CYCLE_BACK.consumeClick()) {
            cycle(player, data, -1);
        }
        while (USE.consumeClick()) {
            Technique t = selectedTechnique(data);
            if (t != null) {
                ClientPacketDistributor.sendToServer(new UseTechniquePayload(t.id));
            }
        }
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
    }
}
