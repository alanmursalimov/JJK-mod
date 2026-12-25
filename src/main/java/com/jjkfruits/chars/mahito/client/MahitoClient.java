package com.jjkfruits.chars.mahito.client;

import com.jjkfruits.chars.mahito.MahitoContent;
import com.jjkfruits.client.fx.BladeArms;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-side setup for Mahito (blade arms, the giant hands of his domain). Called from JJKClient. */
public final class MahitoClient {
    private MahitoClient() {
    }

    public static void init(IEventBus modBus) {
        BladeArms.init(modBus);
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerEntityRenderer(MahitoContent.SOUL_HANDS.get(), SoulHandsRenderer::new));
    }
}
