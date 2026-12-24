package com.jjkfruits.client.story;

import org.lwjgl.glfw.GLFW;

import com.jjkfruits.client.JJKClient;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.StartPath;
import com.jjkfruits.network.OpenGuidePayload;
import com.jjkfruits.network.OpenStartPayload;
import com.jjkfruits.network.StoryActionPayload;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.util.Util;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client side of the story layer: opens the start screen and the guide book when the server says so. */
public final class StoryClient {
    public static final KeyMapping GUIDE = new KeyMapping("key.jjkfruits.guide", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, JJKClient.CATEGORY);

    /** How long an answer to {@link #refreshGuide} is expected. */
    private static final long REFRESH_MILLIS = 3000;

    /** The server is waiting for a choice: show the start screen as soon as nothing else is open. */
    private static boolean startAsked;
    /** An open guide asked for new data at this time; the answer must not reopen a book closed meanwhile. */
    private static long refreshAsked = Long.MIN_VALUE / 2;

    private StoryClient() {
    }

    public static void init(IEventBus modBus) {
        QuestMarker.init(modBus);
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(GUIDE));
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, e -> {
            e.register(OpenStartPayload.TYPE, (p, ctx) -> {
                startAsked = true;
                tryOpenStart(Minecraft.getInstance());
            });
            e.register(OpenGuidePayload.TYPE, (p, ctx) -> openGuide(p));
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> startAsked = false);
        // The book covers the action bar: repeat the server's answer to a button on the book itself.
        NeoForge.EVENT_BUS.addListener(ClientChatReceivedEvent.System.class, e -> {
            if (Minecraft.getInstance().screen instanceof GuideScreen guide) {
                guide.serverMessage(e.getMessage());
            }
        });
    }

    static void send(String action, String arg) {
        ClientPacketDistributor.sendToServer(new StoryActionPayload(action, arg));
    }

    /** Ask for fresh holder and party names for the book that is open now. */
    static void refreshGuide() {
        long now = Util.getMillis();
        if (now - refreshAsked > 1000) {
            refreshAsked = now;
            send("guide", "");
        }
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (startAsked) {
            tryOpenStart(mc);
        }
        while (GUIDE.consumeClick()) {
            if (mc.screen == null && CursedData.get(mc.player).path() != StartPath.UNCHOSEN) {
                refreshAsked = Long.MIN_VALUE / 2;
                send("guide", "");
            }
        }
    }

    private static void tryOpenStart(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        if (CursedData.get(mc.player).path() != StartPath.UNCHOSEN) {
            startAsked = false;
            return;
        }
        // Only take the place of things a held player has no use for; pause, options, loading and disconnect screens stay.
        Screen open = mc.screen;
        if (open == null || open instanceof ChatScreen || open instanceof AbstractContainerScreen<?> || open instanceof GuideScreen) {
            mc.setScreen(new StartScreen());
        }
    }

    private static void openGuide(OpenGuidePayload data) {
        Minecraft mc = Minecraft.getInstance();
        boolean answer = Util.getMillis() - refreshAsked < REFRESH_MILLIS;
        refreshAsked = Long.MIN_VALUE / 2;
        if (mc.screen instanceof GuideScreen guide) {
            guide.update(data);
        } else if (!answer && mc.screen == null && mc.player != null) {
            mc.setScreen(new GuideScreen(data));
        }
    }
}
