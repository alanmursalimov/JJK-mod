package com.jjkfruits.chars.todo.client;

import org.lwjgl.glfw.GLFW;

import com.jjkfruits.client.JJKClient;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.network.UseTechniquePayload;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;

/** Client-side setup for Todo: the Boogie Woogie swap key. Called from JJKClient. */
public final class TodoClient {
    /** Swap with the entity marked by Boogie Woogie: Mark. */
    public static final KeyMapping SWAP_MARKED = new KeyMapping("key.jjkfruits.todo_swap", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, JJKClient.CATEGORY);

    private TodoClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(SWAP_MARKED));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> onClientTick());
    }

    private static void onClientTick() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        while (SWAP_MARKED.consumeClick()) {
            Technique t = Techniques.get("todo_mark_swap");
            if (t != null && Techniques.canUse(CursedData.get(player), t)) {
                ClientPacketDistributor.sendToServer(new UseTechniquePayload(t.id));
            }
        }
    }
}
