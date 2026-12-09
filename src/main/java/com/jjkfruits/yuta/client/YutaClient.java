package com.jjkfruits.yuta.client;

import com.jjkfruits.yuta.YutaContent;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only setup for Yuta (called from JJKClient, client dist only). */
public final class YutaClient {
    private YutaClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class,
            e -> e.registerLayerDefinition(CursedGuardianModel.LAYER, CursedGuardianModel::createBodyLayer));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class,
            e -> e.registerEntityRenderer(YutaContent.CURSED_GUARDIAN.get(), CursedGuardianRenderer::new));
    }
}
